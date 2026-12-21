package cn.axdxa.common.excel.handler;

import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.metadata.Head;
import cn.idev.excel.metadata.data.ImageData;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.write.handler.CellWriteHandler;
import cn.idev.excel.write.handler.context.CellWriteHandlerContext;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.property.ExcelWriteHeadProperty;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.excel.annotation.ExcelImage;
import cn.axdxa.common.excel.core.ExcelImageResolver;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Excel 图片列写出处理器
 *
 * <p>把 {@link ExcelImage} 标注的列由「写字符串」改成「在单元格内嵌图片」。取值器
 * {@link ExcelImageResolver} 负责把字段值（OSS ID、URL 等）变成图片字节，本处理器只做画图。</p>
 *
 * <p><b>为什么用 {@code afterCellDataConverted} 注入图片</b>：fastexcel 写出单个单元格的顺序是
 * 「converterAndSet → convert → afterCellDataConverted → fillImage → fillComment → 按类型写cell」。
 * {@code afterCellDataConverted} 是 {@code fillImage} 之前最后一个能改 cellData 的钩子，
 * 在此把 cellData 置为 {@link CellDataTypeEnum#EMPTY} 并挂上 {@code imageDataList}，
 * 框架随后自己把图画进单元格 —— 无需触碰 POI 底层，写出的文件浏览器与 WPS 都正常显示。</p>
 *
 * <p><b>横向排布</b>：{@link ExcelImage#columns()} 大于 1 时，表头在
 * {@code afterCellDispose} 里合并成「全部表头行 × N 列」的矩形块（单行表头即原来的一行，如「现场照片」
 * 占 3 列；多行表头时跨过所有表头行），数据行不合并 —— 图片按
 * {@code i % columns} 落到同一行内的第几列（{@code ImageData} 的 relative 列偏移）、按
 * {@code i / columns} 换行（top/bottom 磅偏移），行高放大到「行数 × rowHeight」。
 * 为什么不用合并的数据单元格装多张图：合并区只有左上格能放内容，横向合并后一张图就占掉整段，
 * 且 WPS / Excel 365 的「嵌入单元格」图片绑定单个单元格，无法落进合并区。</p>
 *
 * <p><b>为什么要自己设列宽行高</b>：{@code ExcelUtil} 注册的
 * {@code LongestMatchColumnWidthStyleStrategy} 按单元格内容重算列宽，而图片单元格类型是 EMPTY、
 * 长度算作 -1 不参与计算，表头文字会把图片列压成「表头宽度」；{@code @ContentRowHeight} 又会连带
 * 拉高表头行。故这里在 {@code afterCellDispose}（已晚于列宽策略，实测可覆盖）里显式设置。</p>
 *
 * <p>仅支持 xlsx：图片以 POI 的 {@code XSSFClientAnchor} 写入，xls 不支持。</p>
 *
 * @author axdxa
 * @see ExcelImage
 * @see ExcelImageResolver
 */
@Slf4j
public class ExcelImageWriteHandler implements CellWriteHandler {

    /**
     * 图片与单元格四边的内边距（磅），避免图片贴边
     *
     * <p>⚠️ 单位是<b>磅</b>不是像素：fastexcel 把 {@code ImageData} 的 left/top/right/bottom 交给
     * {@code StyleUtil.getCoordinate} → {@code Units.toEMU(double)}，按「磅」换算成 EMU（×12700）。
     * 传像素进去会被当成磅再乘一次，锚点偏移会大到把图片甩出可视区（单元格看起来是空的）。</p>
     */
    private static final int INSET_POINT = 2;

    /** 1 字符宽度对应的工作表宽度单位（POI 的 setColumnWidth 以 1/256 字符为单位） */
    private static final int WIDTH_UNIT_PER_CHAR = 256;

    /** 图片列配置：字段名 → 注解 */
    private final Map<String, ExcelImage> imageFieldMap;

    /** 图片取值器；为 null 时只做表头合并与列宽（导出空模板用），不画图 */
    private final ExcelImageResolver resolver;

    /**
     * @param clazz    导出对象类型（扫描其 {@link ExcelImage} 字段）
     * @param resolver 图片取值器；导出<b>空模板</b>时传 null —— 没有数据行，只需要表头合并与列宽；
     *                 有数据时必须给，否则图片列会退化成一串 OSS ID
     */
    public ExcelImageWriteHandler(Class<?> clazz, ExcelImageResolver resolver) {
        this.imageFieldMap = resolveImageFields(clazz);
        this.resolver = resolver;
        validateColumnLayout(clazz, imageFieldMap);
        log.debug("Excel 图片列解析完成，字段: {}", imageFieldMap.keySet());
    }

    /**
     * 转换后、画图前替换单元格内容：清空文本，改为内嵌图片
     */
    @Override
    public void afterCellDataConverted(CellWriteHandlerContext context) {
        // 表头只画文字，图片挂在数据行上
        if (Boolean.TRUE.equals(context.getHead()) || resolver == null) {
            return;
        }
        ExcelImage excelImage = getExcelImage(context);
        WriteCellData<?> cellData = excelImage == null ? null : context.getFirstCellData();
        if (cellData == null) {
            return;
        }
        // 先取原值再清空 —— 留着会让文字与图片重叠在同一个单元格里
        String value = cellData.getStringValue();
        cellData.setType(CellDataTypeEnum.EMPTY);
        cellData.setStringValue(null);
        if (StringUtils.isBlank(value)) {
            return;
        }
        // 取图：一个字段可能存多张（如逗号分隔的多个 OSS ID）
        List<byte[]> images = resolver.resolveAll(value);
        if (images == null) {
            return;
        }
        // 单张读不出来只跳过它，不影响同一行其它照片
        images = images.stream().filter(image -> image != null && image.length > 0).toList();
        if (images.isEmpty()) {
            // 取不到图（文件已删、OSS 不可达）就留空，不把 OSS ID 之类的原始值写进 Excel
            return;
        }
        int columns = Math.max(1, excelImage.columns());
        int size = images.size();
        // 排成几行：每行 columns 张
        int lines = (size + columns - 1) / columns;
        int bandHeight = excelImage.rowHeight();
        List<ImageData> imageDataList = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            int line = i / columns;
            int slot = i % columns;
            ImageData imageData = new ImageData();
            imageData.setImage(images.get(i));
            // 四边内边距；纵向第 line 行距顶 line*rowHeight、距底 (lines-1-line)*rowHeight，
            // 单位是磅（见 INSET_POINT 的说明）
            imageData.setLeft(INSET_POINT);
            imageData.setRight(INSET_POINT);
            imageData.setTop(line * bandHeight + INSET_POINT);
            imageData.setBottom((lines - 1 - line) * bandHeight + INSET_POINT);
            // 横向第 slot 个格：相对当前单元格右移 slot 列（0 即当前格）；
            // relative 与 absolute 的取舍见 StyleUtil#getCellCoordinate
            imageData.setRelativeFirstColumnIndex(slot);
            imageData.setRelativeLastColumnIndex(slot);
            imageDataList.add(imageData);
        }
        cellData.setImageDataList(imageDataList);
    }

    /**
     * 单元格写完后设置列宽、行高，并在表头行横向合并图片列
     */
    @Override
    public void afterCellDispose(CellWriteHandlerContext context) {
        ExcelImage excelImage = getExcelImage(context);
        if (excelImage == null) {
            return;
        }
        Sheet sheet = context.getWriteSheetHolder().getSheet();
        int firstColumn = context.getColumnIndex();
        int columns = Math.max(1, excelImage.columns());
        // 列宽：晚于 LongestMatchColumnWidthStyleStrategy 执行，此处覆盖其按表头文字算出的宽度；
        // 横向占多列时整段都设成同宽（fastexcel 只为字段写一列，额外那几列没有单元格）
        for (int i = 0; i < columns; i++) {
            sheet.setColumnWidth(firstColumn + i, excelImage.columnWidth() * WIDTH_UNIT_PER_CHAR);
        }
        if (Boolean.TRUE.equals(context.getHead())) {
            WriteSheetHolder sheetHolder = context.getWriteSheetHolder();
            int firstHeadRow = Math.max(0, sheetHolder.relativeHeadRowIndex());
            mergeHeadBlock(sheet, firstHeadRow, firstHeadRow + getHeadRowNumber(context) - 1, firstColumn, columns);
            return;
        }
        // 行高：同一行排了 n 行图就放大到 n * rowHeight；同一行有多个图片列时取最高的一档，
        // 避免小图列的配置把大图列压扁
        Row row = context.getRow();
        WriteCellData<?> cellData = context.getFirstCellData();
        List<ImageData> imageDataList = cellData == null ? null : cellData.getImageDataList();
        int imageCount = imageDataList == null ? 0 : imageDataList.size();
        if (row != null && imageCount > 0) {
            int lines = (imageCount + columns - 1) / columns;
            row.setHeightInPoints(Math.max(row.getHeightInPoints(), excelImage.rowHeight() * lines));
        }
    }

    /**
     * 把表头区里的图片列合并成一个矩形块：全部表头行 × 横向跨度
     *
     * <p>只合并表头：数据行每格要能单独放一张图（尤其「嵌入单元格」的图片绑定单个单元格）。</p>
     *
     * <p>多行表头（{@code @ExcelProperty({"父", "子"})}）下，fastexcel 会把「层数不足」的列自动纵向合并
     * 成 {@code [0..headRowNumber-1] × 单列}，与这里的矩形块重叠。POI 不允许合并区重叠，故先把与目标块
     * 相交的既有合并区全部删掉再加（每次表头行回调都会走到，重复执行是幂等的）。单行表头时目标块就是原来
     * 那一行的横向合并，行为不变。</p>
     *
     * @param sheet       当前工作表
     * @param firstRow    首行表头行号（0-based）
     * @param lastRow     末行表头行号（0-based）
     * @param firstColumn 图片列起始列号（0-based）
     * @param columns     横向跨度
     */
    private void mergeHeadBlock(Sheet sheet, int firstRow, int lastRow, int firstColumn, int columns) {
        if (columns <= 1) {
            return;
        }
        int lastColumn = firstColumn + columns - 1;
        // 倒序删：下标取自当前这一份合并区列表，往回删不会错位
        List<CellRangeAddress> regions = sheet.getMergedRegions();
        for (int i = regions.size() - 1; i >= 0; i--) {
            CellRangeAddress region = regions.get(i);
            boolean intersects = region.getFirstRow() <= lastRow && region.getLastRow() >= firstRow
                && region.getFirstColumn() <= lastColumn && region.getLastColumn() >= firstColumn;
            if (intersects) {
                sheet.removeMergedRegion(i);
            }
        }
        sheet.addMergedRegion(new CellRangeAddress(firstRow, lastRow, firstColumn, lastColumn));
    }

    /**
     * 取当前工作表的表头行数
     *
     * <p>表头行数 = 所有字段 {@code @ExcelProperty.value().length} 的最大值，由框架算好放在写表头属性上；
     * 拿不到时按 1 行处理（单行表头的老行为）。</p>
     *
     * @param context 单元格写出上下文
     * @return 表头行数（至少 1）
     */
    private int getHeadRowNumber(CellWriteHandlerContext context) {
        ExcelWriteHeadProperty headProperty = context.getWriteSheetHolder().getExcelWriteHeadProperty();
        return headProperty == null ? 1 : Math.max(1, headProperty.getHeadRowNumber());
    }

    /**
     * 取当前单元格对应的图片列配置
     *
     * <p>非图片列、以及模板填充等拿不到字段信息的场景一律返回 null，直接放行不干预。</p>
     *
     * @param context 单元格写出上下文
     * @return 图片列注解；不是图片列时返回 null
     */
    private ExcelImage getExcelImage(CellWriteHandlerContext context) {
        if (imageFieldMap.isEmpty()) {
            return null;
        }
        Head headData = context.getHeadData();
        if (headData == null || headData.getFieldName() == null) {
            return null;
        }
        return imageFieldMap.get(headData.getFieldName());
    }

    /**
     * 扫描类字段，收集 {@link ExcelImage} 标注的列
     *
     * @param clazz 导出对象类型
     * @return 字段名 → 注解（无图片列时返回空 Map）
     */
    private static Map<String, ExcelImage> resolveImageFields(Class<?> clazz) {
        Map<String, ExcelImage> map = new HashMap<>();
        for (Field field : clazz.getDeclaredFields()) {
            ExcelImage excelImage = field.getAnnotation(ExcelImage.class);
            if (excelImage != null) {
                map.put(field.getName(), excelImage);
            }
        }
        return map;
    }

    /**
     * 校验横向跨列的图片字段排在了最后一列
     *
     * <p>fastexcel 只为字段写一列，{@code columns > 1} 时后面那些列是靠表头合并与锚点偏移「借」出来的；
     * 若后面还有别的 {@code @ExcelProperty} 列，图片会直接叠到它们上面。故越界即抛，构造时快速失败。</p>
     *
     * @param clazz         导出对象类型
     * @param imageFieldMap 图片字段（字段名 → 注解）
     */
    private static void validateColumnLayout(Class<?> clazz, Map<String, ExcelImage> imageFieldMap) {
        boolean spanned = false;
        for (Field field : clazz.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            if (spanned && field.getAnnotation(ExcelProperty.class) != null) {
                throw new ServiceException("Excel 图片列横向跨多列时必须是最后一列: "
                    + clazz.getSimpleName() + "#" + field.getName());
            }
            ExcelImage excelImage = imageFieldMap.get(field.getName());
            if (excelImage == null) {
                continue;
            }
            if (excelImage.columns() < 1) {
                throw new ServiceException("Excel 图片列的 columns 不能小于 1: "
                    + clazz.getSimpleName() + "#" + field.getName());
            }
            spanned = excelImage.columns() > 1;
        }
    }
}
