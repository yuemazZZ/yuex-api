package cn.axdxa.common.excel.core;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.util.IOUtils;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Excel「嵌入单元格」图片读取器（WPS / Excel 365）
 *
 * <p>POI 没有读这类图片的高层 API（它只认 drawing 层的浮动图片），这里直接解析 xlsx 包内的 XML。
 * WPS 与 Excel 365 是两套互不兼容的格式，分别解析后合并：</p>
 *
 * <ul>
 *     <li><b>WPS</b>：图片清单在 {@code xl/cellimages.xml}（每个 {@code <xdr:pic>} 里
 *     {@code <xdr:cNvPr name="ID_xxx">} + {@code <a:blip r:embed="rIdN">}），单元格里存
 *     {@code _xlfn.DISPIMG("ID_xxx",1)} 公式；按 ID 对上就是该格的图。</li>
 *     <li><b>Excel 365</b>：单元格带 {@code vm} 属性 → {@code xl/metadata.xml} 的 valueMetadata
 *     第 N 条 → {@code xl/richData/rdrichvalue.xml} 的富值 → 按
 *     {@code rdrichvaluestructure.xml} 里 {@code _rvRel:LocalImageIdentifier} 的位置取关系下标 →
 *     {@code xl/richData/richValueRel.xml} 的 {@code <rel r:id>}。</li>
 * </ul>
 *
 * <p>解析全程按 localName 取节点（不依赖具体命名空间前缀）、禁用 DTD 与外部实体；任何一步失败
 * 都只记 warn 并返回已解析到的部分 —— 图片读不到不该让整份文件导不进来，文本字段照常导入，
 * 图片列的必填约束另由 JSR-303 兜住。</p>
 *
 * @author axdxa
 * @see ExcelImageImportListener
 */
@Slf4j
final class ExcelEmbeddedImageReader {

    /** WPS 的嵌入图片清单 */
    private static final String WPS_CELL_IMAGES_PART = "/xl/cellimages.xml";

    /** Excel 365 富值元数据（把单元格的 vm 映射到富值下标） */
    private static final String METADATA_PART = "/xl/metadata.xml";

    /** Excel 365 富值表 */
    private static final String RICH_VALUE_PART = "/xl/richData/rdrichvalue.xml";

    /** Excel 365 富值结构表（每个富值各位的含义） */
    private static final String RICH_VALUE_STRUCTURE_PART = "/xl/richData/rdrichvaluestructure.xml";

    /** Excel 365 富值图片关系表 */
    private static final String RICH_VALUE_REL_PART = "/xl/richData/richValueRel.xml";

    /** 富值结构里「本地图片标识」这个键名，它的位置就是图片关系下标在 {@code <v>} 里的下标 */
    private static final String LOCAL_IMAGE_KEY = "_rvRel:LocalImageIdentifier";

    /** WPS 单元格公式 {@code _xlfn.DISPIMG("ID_xxx",1)} */
    private static final Pattern DISPIMG_PATTERN = Pattern.compile("DISPIMG\\s*\\(\\s*\"([^\"]+)\"");

    /** 工具类，禁止实例化 */
    private ExcelEmbeddedImageReader() {
    }

    /**
     * 读取一个工作表里的全部「嵌入单元格」图片
     *
     * @param sheet 目标工作表（与浮动图片同一套 0-based 行/列号）
     * @return {@code "row:col"} → 该格图片（按单元格顺序收集，通常一格一张）；读不到返回空 Map
     */
    static Map<String, List<byte[]>> read(XSSFSheet sheet) {
        Map<String, List<byte[]>> result = new HashMap<>();
        try {
            OPCPackage pkg = sheet.getWorkbook().getPackage();
            if (pkg == null) {
                return result;
            }
            // 两套格式分别解析：同一个文件里只会有其中一套，缺什么返回空 Map，逐个单元格再按格式认
            Map<String, byte[]> wpsImages = readWpsCellImages(pkg);
            Map<Integer, byte[]> richImages = readRichValueImages(pkg);
            if (wpsImages.isEmpty() && richImages.isEmpty()) {
                return result;
            }
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (!(cell instanceof XSSFCell xssfCell)) {
                        continue;
                    }
                    byte[] bytes = findImage(xssfCell, wpsImages, richImages);
                    if (bytes != null) {
                        result.computeIfAbsent(row.getRowNum() + ":" + cell.getColumnIndex(),
                            k -> new ArrayList<>()).add(bytes);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("读取 Excel 嵌入单元格图片失败，将按无图处理", e);
        }
        return result;
    }

    /**
     * 单格取图：先认 WPS 的 DISPIMG 公式，再认 Excel 365 的 vm
     *
     * @param cell      当前单元格
     * @param wpsImages WPS 图片：ID → 字节
     * @param richImages Excel 365 图片：1-based valueMetadata 下标 → 字节
     * @return 图片字节；该格不是嵌入图片时返回 null
     */
    private static byte[] findImage(XSSFCell cell, Map<String, byte[]> wpsImages, Map<Integer, byte[]> richImages) {
        if (!wpsImages.isEmpty() && cell.getCellType() == CellType.FORMULA) {
            String formula = cell.getCellFormula();
            if (formula != null) {
                Matcher matcher = DISPIMG_PATTERN.matcher(formula);
                if (matcher.find()) {
                    return wpsImages.get(matcher.group(1));
                }
            }
        }
        if (!richImages.isEmpty() && cell.getCTCell().isSetVm()) {
            return richImages.get((int) cell.getCTCell().getVm());
        }
        return null;
    }

    /**
     * 解析 WPS 的 {@code xl/cellimages.xml}
     *
     * @param pkg xlsx 包
     * @return 图片 ID（{@code cNvPr@name}）→ 图片字节
     */
    private static Map<String, byte[]> readWpsCellImages(OPCPackage pkg) throws Exception {
        Map<String, byte[]> result = new HashMap<>();
        PackagePart part = findPart(pkg, WPS_CELL_IMAGES_PART);
        if (part == null) {
            return result;
        }
        Document doc = parse(part);
        NodeList pics = doc.getElementsByTagNameNS("*", "pic");
        for (int i = 0; i < pics.getLength(); i++) {
            Element pic = (Element) pics.item(i);
            Element nonVisual = first(pic, "cNvPr");
            Element blip = first(pic, "blip");
            if (nonVisual == null || blip == null) {
                continue;
            }
            String id = nonVisual.getAttribute("name");
            // 图片关系名带命名空间（r:embed），按 localName 取
            String relId = attribute(blip, "embed");
            if (id.isEmpty() || relId == null) {
                continue;
            }
            byte[] bytes = readRelatedPart(part, relId);
            if (bytes != null) {
                result.put(id, bytes);
            }
        }
        return result;
    }

    /**
     * 解析 Excel 365 的富值图片
     *
     * <p>链路：单元格 {@code vm}（1-based）→ valueMetadata 的 {@code rc@v}（富值下标）→
     * 富值结构里 {@code _rvRel:LocalImageIdentifier} 的位置 → 富值 {@code <v>} 里的图片关系下标 →
     * {@code <rel r:id>} → media 部件。</p>
     *
     * @param pkg xlsx 包
     * @return 1-based valueMetadata 下标 → 图片字节
     */
    private static Map<Integer, byte[]> readRichValueImages(OPCPackage pkg) throws Exception {
        Map<Integer, byte[]> result = new HashMap<>();
        PackagePart metadataPart = findPart(pkg, METADATA_PART);
        PackagePart richPart = findPart(pkg, RICH_VALUE_PART);
        PackagePart structPart = findPart(pkg, RICH_VALUE_STRUCTURE_PART);
        PackagePart relPart = findPart(pkg, RICH_VALUE_REL_PART);
        if (metadataPart == null || richPart == null || structPart == null || relPart == null) {
            return result;
        }
        // 富值结构：每个 <s> 是一组键名，记下「图片关系下标」在值列表里的位置
        List<List<String>> structures = new ArrayList<>();
        NodeList structNodes = parse(structPart).getElementsByTagNameNS("*", "s");
        for (int i = 0; i < structNodes.getLength(); i++) {
            NodeList keys = ((Element) structNodes.item(i)).getElementsByTagNameNS("*", "k");
            List<String> names = new ArrayList<>(keys.getLength());
            for (int j = 0; j < keys.getLength(); j++) {
                names.add(((Element) keys.item(j)).getAttribute("n"));
            }
            structures.add(names);
        }
        if (structures.isEmpty()) {
            return result;
        }
        // 富值表：rvb@i 是富值下标，<v> 按结构顺序列出各键的值
        Map<Integer, Integer> imageRelIndexByRichValue = new HashMap<>();
        NodeList richNodes = parse(richPart).getElementsByTagNameNS("*", "rvb");
        for (int i = 0; i < richNodes.getLength(); i++) {
            Element richValue = (Element) richNodes.item(i);
            int structureIndex = parseInt(attribute(richValue, "s"), 0);
            if (structureIndex < 0 || structureIndex >= structures.size()) {
                structureIndex = 0;
            }
            int keyIndex = structures.get(structureIndex).indexOf(LOCAL_IMAGE_KEY);
            if (keyIndex < 0) {
                continue;
            }
            NodeList values = richValue.getElementsByTagNameNS("*", "v");
            if (keyIndex >= values.getLength()) {
                continue;
            }
            int richValueIndex = parseInt(attribute(richValue, "i"), i);
            imageRelIndexByRichValue.put(richValueIndex, parseInt(values.item(keyIndex).getTextContent(), -1));
        }
        // 图片关系表：<rel r:id="..."/> 按顺序对应上面的下标
        List<String> relationships = new ArrayList<>();
        NodeList relNodes = parse(relPart).getElementsByTagNameNS("*", "rel");
        for (int i = 0; i < relNodes.getLength(); i++) {
            relationships.add(attribute((Element) relNodes.item(i), "id"));
        }
        // 元数据：单元格的 vm 是 1-based 的 valueMetadata 下标，rc@v 指向富值下标。
        // metadataType 里 name=XLRICHVALUE 的类型序号（1-based）就是图片富值的 rc@t，取不到就不筛类型
        Document metadata = parse(metadataPart);
        int richValueType = 0;
        NodeList types = metadata.getElementsByTagNameNS("*", "metadataType");
        for (int i = 0; i < types.getLength(); i++) {
            if ("XLRICHVALUE".equals(((Element) types.item(i)).getAttribute("name"))) {
                richValueType = i + 1;
                break;
            }
        }
        Element valueMetadata = first(metadata.getDocumentElement(), "valueMetadata");
        if (valueMetadata == null) {
            return result;
        }
        NodeList blocks = valueMetadata.getElementsByTagNameNS("*", "bk");
        for (int i = 0; i < blocks.getLength(); i++) {
            NodeList refs = ((Element) blocks.item(i)).getElementsByTagNameNS("*", "rc");
            int richValueIndex = -1;
            for (int j = 0; j < refs.getLength(); j++) {
                Element ref = (Element) refs.item(j);
                int type = parseInt(ref.getAttribute("t"), -1);
                if (richValueType > 0 && type != richValueType) {
                    continue;
                }
                richValueIndex = parseInt(ref.getAttribute("v"), -1);
                break;
            }
            if (richValueIndex < 0) {
                continue;
            }
            Integer relIndex = imageRelIndexByRichValue.get(richValueIndex);
            if (relIndex == null || relIndex < 0 || relIndex >= relationships.size()) {
                continue;
            }
            byte[] bytes = readRelatedPart(relPart, relationships.get(relIndex));
            if (bytes != null) {
                result.put(i + 1, bytes);
            }
        }
        return result;
    }

    /**
     * 按部件名（不区分大小写）找包内部件
     *
     * @param pkg  xlsx 包
     * @param name 部件全名，如 {@code /xl/cellimages.xml}
     * @return 部件；不存在返回 null
     */
    private static PackagePart findPart(OPCPackage pkg, String name) throws Exception {
        for (PackagePart part : pkg.getParts()) {
            if (name.equalsIgnoreCase(part.getPartName().getName())) {
                return part;
            }
        }
        return null;
    }

    /**
     * 读取部件内部某个关系指向的部件内容（典型是 media 下的图片）
     *
     * @param source 关系所在的部件
     * @param relId  关系 ID（如 rId1）
     * @return 被引用部件的字节；关系或目标不存在返回 null
     */
    private static byte[] readRelatedPart(PackagePart source, String relId) throws Exception {
        PackageRelationship relationship = source.getRelationship(relId);
        if (relationship == null) {
            return null;
        }
        PackagePart target = source.getRelatedPart(relationship);
        if (target == null) {
            return null;
        }
        try (InputStream in = target.getInputStream()) {
            return IOUtils.toByteArray(in);
        }
    }

    /**
     * 解析 XML 部件（禁用 DTD 与外部实体，防 XXE）
     *
     * @param part 部件
     * @return DOM 文档
     */
    private static Document parse(PackagePart part) throws Exception {
        try (InputStream in = part.getInputStream()) {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder().parse(in);
        }
    }

    /**
     * 取第一个匹配 localName 的后代元素
     *
     * @param parent    父元素
     * @param localName 本地名（不含命名空间前缀）
     * @return 匹配元素；不存在返回 null
     */
    private static Element first(Element parent, String localName) {
        NodeList nodes = parent.getElementsByTagNameNS("*", localName);
        return nodes.getLength() == 0 ? null : (Element) nodes.item(0);
    }

    /**
     * 按 localName 取属性值（兼容 {@code r:embed} 这类带前缀的无命名空间感知属性）
     *
     * @param element   元素
     * @param localName 属性本地名
     * @return 属性值；不存在返回 null
     */
    private static String attribute(Element element, String localName) {
        NamedNodeMap attributes = element.getAttributes();
        for (int i = 0; i < attributes.getLength(); i++) {
            Node attr = attributes.item(i);
            if (localName.equals(attr.getLocalName()) || localName.equals(attr.getNodeName())) {
                return attr.getNodeValue();
            }
        }
        return null;
    }

    /**
     * 宽松解析整数：解析不了返回默认值
     *
     * @param value        原字符串
     * @param defaultValue 默认值
     * @return 解析结果
     */
    private static int parseInt(String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
