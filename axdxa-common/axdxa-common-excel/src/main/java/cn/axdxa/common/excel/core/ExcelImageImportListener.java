package cn.axdxa.common.excel.core;

import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.context.AnalysisContext;
import cn.idev.excel.event.AnalysisEventListener;
import cn.idev.excel.exception.ExcelAnalysisException;
import cn.idev.excel.exception.ExcelDataConvertException;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.StreamUtils;
import cn.axdxa.common.core.utils.ValidatorUtils;
import cn.axdxa.common.core.utils.reflect.ReflectUtils;
import cn.axdxa.common.excel.annotation.ExcelImage;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFPicture;
import org.apache.poi.xssf.usermodel.XSSFShape;
import org.apache.poi.xssf.usermodel.XSSFSheet;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Excel 图片列导入监听器抽象基类
 *
 * <p>用于「Excel 单元格中嵌入图片、解析时取图后另行落库」的场景：导入对象的图片列字段标
 * {@link ExcelImage}（与导出对象同一套注解），本基类自动从该注解识别图片列，
 * {@link #invoke} 时按行取图交给 {@link ExcelImageUploader} 存到业务侧（典型是上传 OSS），
 * 再把返回的值（如 OSS ID）写回字段，子类只需实现 {@link #saveData} 落库 ——
 * <b>列名不必在代码里硬编码</b>，与导出侧 {@link cn.axdxa.common.excel.handler.ExcelImageWriteHandler}
 * 的「扫注解认列」保持对称。</p>
 *
 * <p><b>横向占多列（{@link ExcelImage#columns()}）</b>：图片列的表头是一段横向合并区（如「现场照片」
 * 占 3 列）。取图时不是按「哪一格有图」，而是按<b>该表头下这一行的整段列区间</b>收集——图片只要落在
 * 区间内任意一格都算（甚至不要求左上角对准某一格），这正是导入侧能同时认「浮于单元格上方」与
 * WPS / Excel 365「嵌入单元格」两种图片的前提。表头没合并时按 {@code columns} 声明的跨度兜底。
 * 收集顺序：从左到右逐列、同格多图按文件里的出现顺序。</p>
 *
 * <p><b>两种图片来源</b>：drawing 层的浮动图片由 POI 直接读；「嵌入单元格」图片（WPS 的
 * {@code DISPIMG}、Excel 365 的富值）POI 读不到，由 {@link ExcelEmbeddedImageReader} 自己解析
 * xlsx 包内 XML。两套按 {@code 行:列} 合并，同一格先浮动后嵌入。</p>
 *
 * <p><b>为什么构造参数是整份文件的字节而不是流</b>：fastexcel 1.3.0 不暴露底层 POI Sheet，且
 * {@code CellExtraTypeEnum} 不含 PICTURE —— 图片只能由 POI 自己打开工作簿读。而 POI 的
 * {@code WorkbookFactory.create} 会读尽并关闭入流，两份解析不能共用同一个流。故本基类只接收
 * {@code byte[]}，内部自建 POI 那份流（调用方无法把同一个流同时喂给两边导致读空）；
 * 调用方另外给 fastexcel 一份 {@code new ByteArrayInputStream(bytes)} 走文本字段解析即可。</p>
 *
 * <p>仅支持 xlsx（POI 的 XSSF 模型）；xls 因 drawing API 不同会被静默忽略图片，
 * 仅按文本导入，缺失的图片列由子类的 JSR-303 校验或业务校验兜住。</p>
 *
 * <p>抽象方法（子类必须实现）：</p>
 * <ul>
 *     <li>{@link #saveData(Object, int)} —— 完成一行图片绑定后的落库逻辑（新增/更新等业务规则
 *     由子类决定）。</li>
 * </ul>
 *
 * <p>可选钩子（带默认实现，子类按需覆盖）：</p>
 * <ul>
 *     <li>{@link #formatSuccess} —— 成功行的展示文案，默认「导入成功」。</li>
 *     <li>{@link #formatErrorPrefix} —— 失败行的展示前缀，默认「第N行」。</li>
 * </ul>
 *
 * <p>约定：</p>
 * <ul>
 *     <li>行/列号均为 POI 0-based 坐标；fastexcel 内部读到的 {@code rowIndex} 同样为 0-based，
 *     两者可直接对照。</li>
 *     <li>标了 {@link ExcelImage} 的字段<b>必须是 String</b>（存放 OSS ID、图片 URL 等定位信息），
 *     否则在构造时抛 {@link ServiceException} 快速失败，不会拖到逐行导入才报类型转换错误。</li>
 *     <li>列名取字段的 {@link ExcelProperty#value()}；没写注解时跟 fastexcel 一致，回落到字段名。</li>
 *     <li>只读<b>第一张工作表</b>的图片与合并区域 —— fastexcel 的导入固定读第一张，别的 sheet
 *     按同坐标混进来只会串行。</li>
 *     <li>表头里没有出现的图片列、以及取不到图的行，字段保持原值（即 null），不报错。</li>
 *     <li><b>一段列区间内可以有多张图</b>：逐张调存图器，返回值用英文逗号拼接后写回字段
 *     （与导出侧「多张图横向排在同一行、排满换行」对称）。</li>
 *     <li>JSR-303 校验（{@link ValidatorUtils#validate}）默认开启，由构造参数控制，
 *     在 {@link #saveData} <b>之前</b>执行 —— 校验失败的行不会落库。</li>
 *     <li><b>校验走的是 Default 组</b>（空 groups 调用）：导入对象上的约束<b>不要标 {@code groups}</b>。
 *     业务 Bo 上那套 {@code AddGroup / EditGroup} 在导入链路上永远不触发，照搬过来会让校验静默失效。</li>
 *     <li>图片列配合 {@code @NotBlank} 即可实现「必须有图」—— 取不到图时字段是 null，正好被拦下。</li>
 *     <li><b>失败行的图片会回滚</b>：存图发生在上面的校验/落库之前，所以校验失败、落库失败（含
 *     `saveData` 抛异常）时，本行已存进去的图片会按张回调
 *     {@link ExcelImageUploader#rollback} 交实现方清理（每张各回调一次）。成功的行不回调；
 *     回滚自身的异常只记 warn，不会顶掉该行真正的失败原因。</li>
 *     <li>回滚只负责「本行刚存进去的图片」。若子类的 {@code saveData} 是分步写库、可能在抛异常前
 *     已经把图片 ID 落到了业务表，子类需自己保证「要么整行成功，要么抛异常前不留引用」，
 *     否则回滚会删掉仍被引用的图片。</li>
 * </ul>
 *
 * @author axdxa
 * @see ExcelImage
 * @see ExcelImageUploader
 */
@Slf4j
public abstract class ExcelImageImportListener<V> extends AnalysisEventListener<V> implements ExcelListener<V> {

    /** 是否在校验阶段调用 {@link ValidatorUtils#validate}（默认 true；{@code null} / false 表示否） */
    private final Boolean isValidate;

    /** 图片列存图器：把图片字节存到业务侧并返回写回字段的值 */
    private final ExcelImageUploader imageUploader;

    /** 表头列名 → 图片字段（构造时由 {@link ExcelImage} 扫描得出，不可变） */
    private final Map<String, Field> imageFieldMap;

    /**
     * POI 0-based "row:col" -> 该格的图片字节（浮动图片 + 嵌入单元格图片，按出现顺序排列）；
     * 构造时一次性加载，只含第一张工作表
     */
    private final Map<String, List<byte[]>> pictureMap;

    /** 第一张工作表的合并区域（构造时快照，用来把图片列的单个表头格扩成一整段列区间） */
    private final List<CellRangeAddress> mergedRegions;

    /** 图片字段 → 该行要收集的列区间 [startCol, endCol]（解析表头后建立，POI 0-based） */
    private final Map<Field, int[]> imageBands = new LinkedHashMap<>();

    /** 表头：列号 -> 列名（仅用于 {@link #onException} 报错时定位） */
    private Map<Integer, String> headMap;

    /** 累计成功条数 */
    private int successNum = 0;
    /** 累计失败条数 */
    private int failureNum = 0;
    /** 累计成功文案（HTML，<br/> 换行） */
    private final StringBuilder successMsg = new StringBuilder();
    /** 累计失败文案（HTML，<br/> 换行） */
    private final StringBuilder failureMsg = new StringBuilder();

    /**
     * 本行已写回字段的图片引用（用于行失败时回滚）
     *
     * @param fieldName 图片列的字段名
     * @param value     写回字段的值（即存图器的返回值）
     */
    private record UploadedImage(String fieldName, String value) {
    }

    /**
     * 图片索引：POI 读出来的两样东西一次返回（构造时算完就不再变）
     *
     * @param pictures      0-based "row:col" → 该格图片
     * @param mergedRegions 第一张工作表的合并区域
     */
    private record PictureIndex(Map<String, List<byte[]>> pictures, List<CellRangeAddress> mergedRegions) {
    }

    /**
     * 默认开启 JSR-303 校验的构造器
     *
     * <p>与 {@link DefaultExcelListener} 保持一致：默认按 <b>Default 组</b>校验导入对象，
     * 导入对象上标了约束（如 {@code @NotBlank}）即生效。需要关闭时用四参构造器传
     * {@code Boolean.FALSE}。</p>
     *
     * @param pictureBytes  整份 Excel 文件的字节（POI 据此自建流读图；fastexcel 那份请另传入流）
     * @param voClass       导入对象类型，扫描其 {@link ExcelImage} 字段确定图片列
     * @param imageUploader 图片列存图器
     */
    protected ExcelImageImportListener(byte[] pictureBytes, Class<V> voClass, ExcelImageUploader imageUploader) {
        this(pictureBytes, voClass, imageUploader, Boolean.TRUE);
    }

    /**
     * 完整构造器
     *
     * @param pictureBytes  整份 Excel 文件的字节（POI 据此自建流读图；fastexcel 那份请另传入流）
     * @param voClass       导入对象类型，扫描其 {@link ExcelImage} 字段确定图片列
     * @param imageUploader 图片列存图器
     * @param isValidate    是否在校验阶段调用 {@link ValidatorUtils#validate}
     */
    protected ExcelImageImportListener(byte[] pictureBytes, Class<V> voClass, ExcelImageUploader imageUploader, Boolean isValidate) {
        this.isValidate = isValidate;
        this.imageUploader = imageUploader;
        this.imageFieldMap = resolveImageFields(voClass);
        // 没有图片列就不需要存图器；有图片列却没给存图器属于配置错误，构造时直接失败
        if (!imageFieldMap.isEmpty() && imageUploader == null) {
            throw new ServiceException("Excel 图片列缺少存图器: " + voClass.getSimpleName());
        }
        PictureIndex index = loadPictures(pictureBytes);
        this.pictureMap = index.pictures();
        this.mergedRegions = index.mergedRegions();
    }

    /**
     * 通过 POI 打开工作簿，读第一张工作表的浮动图片与嵌入单元格图片，按 (row,col) 建立图片索引
     *
     * <p>浮动图片取 {@code XSSFDrawing} 里每个图片锚点的左上角所在格（{@code row1/col1}）；
     * 「嵌入单元格」图片 POI 读不到，交给 {@link ExcelEmbeddedImageReader} 自己解析包内 XML，
     * 同一格时浮动在前、嵌入在后。</p>
     *
     * <p>POI 读取失败（加密文件、损坏、流被关闭等）时按"无图片"继续，不阻塞文本字段
     * 导入。仅 xlsx（XSSF）支持图片，xls 直接跳过。</p>
     *
     * @param pictureBytes 整份 Excel 文件的字节
     * @return 图片索引 + 合并区域快照
     */
    private PictureIndex loadPictures(byte[] pictureBytes) {
        Map<String, List<byte[]>> map = new HashMap<>();
        List<CellRangeAddress> merged = new ArrayList<>();
        if (pictureBytes == null || pictureBytes.length == 0) {
            return new PictureIndex(map, merged);
        }
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(pictureBytes))) {
            // 只读第一张：fastexcel 的导入固定取第一张工作表，别的 sheet 的图片按同坐标混进来会串行
            if (wb.getNumberOfSheets() == 0 || !(wb.getSheetAt(0) instanceof XSSFSheet sheet)) {
                return new PictureIndex(map, merged);
            }
            merged.addAll(sheet.getMergedRegions());
            // 1. 浮动图片（drawing 层）
            XSSFDrawing drawing = sheet.getDrawingPatriarch();
            if (drawing != null) {
                for (XSSFShape shape : drawing.getShapes()) {
                    if (!(shape instanceof XSSFPicture pic)) {
                        continue;
                    }
                    XSSFClientAnchor anchor = pic.getClientAnchor();
                    if (anchor == null) {
                        continue;
                    }
                    addPicture(map, anchor.getRow1(), anchor.getCol1(), pic.getPictureData().getData());
                }
            }
            // 2. 嵌入单元格图片（WPS DISPIMG / Excel 365 富值），同一格追加在浮动图片之后
            ExcelEmbeddedImageReader.read(sheet).forEach((key, images) ->
                map.computeIfAbsent(key, k -> new ArrayList<>()).addAll(images));
        } catch (Exception e) {
            log.warn("读取 Excel 图片失败，将按纯文本导入", e);
        }
        return new PictureIndex(map, merged);
    }

    /**
     * 往索引里追加一张图（同一格多张按出现顺序累加，不是后一张覆盖前一张）
     *
     * @param map 图片索引
     * @param row POI 0-based 行号
     * @param col POI 0-based 列号
     * @param bytes 图片字节
     */
    private static void addPicture(Map<String, List<byte[]>> map, int row, int col, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return;
        }
        map.computeIfAbsent(row + ":" + col, k -> new ArrayList<>()).add(bytes);
    }

    /**
     * 头部映射回调：把表头列名对到 {@link ExcelImage} 字段，并算出该字段的列区间
     *
     * <p>列区间的来源是表头的合并区域（导出模板就是横向合并的）；用户手工拆掉合并时按注解
     * {@link ExcelImage#columns()} 的跨度兜底，取图逻辑不变。</p>
     *
     * <p>表头里没出现的图片列会被静默忽略（debug 日志可见），不会抛错。</p>
     */
    @Override
    public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
        this.headMap = headMap;
        if (imageFieldMap.isEmpty()) {
            return;
        }
        int headRow = context.readRowHolder().getRowIndex();
        for (Map.Entry<Integer, String> e : headMap.entrySet()) {
            Field field = e.getValue() == null ? null : imageFieldMap.get(e.getValue());
            if (field == null || imageBands.containsKey(field)) {
                continue;
            }
            int column = e.getKey();
            int start = column;
            int end = column;
            CellRangeAddress merged = findMergedRegion(headRow, column);
            if (merged != null) {
                // 表头是横向合并的：区间就是整段合并区（图片落在其中任意一列都算）
                start = Math.min(column, merged.getFirstColumn());
                end = Math.max(column, merged.getLastColumn());
            } else {
                // 没有合并区（用户手工拆了）：按注解声明的跨度向右展开
                ExcelImage excelImage = field.getAnnotation(ExcelImage.class);
                end = column + Math.max(1, excelImage == null ? 1 : excelImage.columns()) - 1;
            }
            imageBands.put(field, new int[]{start, end});
        }
        log.debug("Excel 图片列解析完成: {}", imageBands);
    }

    /**
     * 找包含指定单元格的合并区域
     *
     * @param row 0-based 行号
     * @param col 0-based 列号
     * @return 合并区域；不在任何合并区里返回 null
     */
    private CellRangeAddress findMergedRegion(int row, int col) {
        for (CellRangeAddress region : mergedRegions) {
            if (region.isInRange(row, col)) {
                return region;
            }
        }
        return null;
    }

    /**
     * 单元格转换 / 校验异常翻译
     *
     * <p>对应行为参照 {@link DefaultExcelListener#onException}。fastexcel 抛出
     * {@link ExcelAnalysisException} 后会跳过当前行但继续解析后续行；
     * 本方法不会修改 {@code successNum / failureNum} 计数 —— 失败行计数统一在
     * {@link #invoke} 内累计，避免与 {@code invoke} 的 try-catch 双重计数。</p>
     */
    @Override
    public void onException(Exception exception, AnalysisContext context) throws Exception {
        String errMsg;
        if (exception instanceof ExcelDataConvertException ex) {
            Integer rowIndex = ex.getRowIndex();
            Integer columnIndex = ex.getColumnIndex();
            String columnName = headMap != null ? headMap.get(columnIndex) : null;
            errMsg = String.format("第%d行-第%d列-表头%s: 解析异常",
                rowIndex + 1, columnIndex + 1, columnName);
        } else if (exception instanceof ConstraintViolationException ex) {
            Set<ConstraintViolation<?>> violations = ex.getConstraintViolations();
            String msg = StreamUtils.join(violations, ConstraintViolation::getMessage, ", ");
            int rowIdx = context.readRowHolder().getRowIndex() + 1;
            errMsg = String.format("第%d行数据校验异常: %s", rowIdx, msg);
        } else {
            errMsg = exception.getMessage();
        }
        log.error("Excel 导入异常: {}", errMsg, exception);
        throw new ExcelAnalysisException(errMsg);
    }

    /**
     * 每行数据回调：取图 → 存图写回字段 → 校验 → 落库（子类实现）→ 累计成功/失败
     *
     * <p>存图发生在前两步之前，故任一步失败都要把本行已存进去的图片回滚掉
     * （{@link ExcelImageUploader#rollback}），否则失败行会留成无引用的孤儿数据。</p>
     */
    @Override
    public void invoke(V data, AnalysisContext context) {
        int rowIdx = context.readRowHolder().getRowIndex();
        // 本行已写回字段的图片，行失败时按此回滚；放在 try 外，上传到一半抛异常也能拿到已成功的那部分
        List<UploadedImage> uploaded = new ArrayList<>();
        try {
            // 1. 把图片字节存起来并把返回值写回 vo 字段
            applyImages(data, rowIdx, uploaded);
            // 2. 可选 JSR-303 校验
            if (Boolean.TRUE.equals(isValidate)) {
                ValidatorUtils.validate(data);
            }
            // 3. 落库（子类实现）
            saveData(data, rowIdx);
            successNum++;
            successMsg.append("<br/>").append(successNum).append("、").append(formatSuccess(data, rowIdx));
        } catch (ConstraintViolationException cvException) {
            rollbackUploads(uploaded);
            failureNum++;
            String message = StreamUtils.join(cvException.getConstraintViolations(), ConstraintViolation::getMessage, ", ");
            failureMsg.append("<br/>").append(failureNum).append("、")
                .append(formatErrorPrefix(data, rowIdx)).append(" 校验失败：").append(message);
            log.error("Excel 导入校验失败: {}", message, cvException);
        } catch (Exception e) {
            rollbackUploads(uploaded);
            failureNum++;
            String message = e.getMessage();
            failureMsg.append("<br/>").append(failureNum).append("、")
                .append(formatErrorPrefix(data, rowIdx)).append(" 导入失败：").append(message);
            log.error("Excel 导入失败: {}", message, e);
        }
    }

    /**
     * 取本行各图片列区间的字节 → 交存图器存起来 → 把返回值写回 vo 对应字段
     *
     * <p>按列区间从左到右逐列收集：图片落在区间内任意一格都算，同格多张按文件里的顺序。
     * 该行某列区间内没有图片时跳过，字段保持原值（即 null），不覆盖也不报错；存图器返回 null
     * 同样视为"该列留空"。每张图存完就往 {@code uploaded} 里记一条，供行失败时回滚。</p>
     *
     * @param data     当前行 vo
     * @param rowIdx   POI 0-based 行号
     * @param uploaded 本行已上传的图片，出参（按上传顺序追加，一张一条）
     */
    private void applyImages(V data, int rowIdx, List<UploadedImage> uploaded) {
        for (Map.Entry<Field, int[]> entry : imageBands.entrySet()) {
            Field field = entry.getKey();
            int start = entry.getValue()[0];
            int end = entry.getValue()[1];
            List<byte[]> pictures = new ArrayList<>();
            for (int col = start; col <= end; col++) {
                List<byte[]> cellPictures = pictureMap.get(rowIdx + ":" + col);
                if (cellPictures != null) {
                    pictures.addAll(cellPictures);
                }
            }
            if (pictures.isEmpty()) {
                continue;
            }
            List<String> values = new ArrayList<>(pictures.size());
            for (byte[] bytes : pictures) {
                if (bytes == null || bytes.length == 0) {
                    continue;
                }
                String value = imageUploader.upload(field.getName(), bytes);
                if (value == null) {
                    continue;
                }
                uploaded.add(new UploadedImage(field.getName(), value));
                values.add(value);
            }
            if (!values.isEmpty()) {
                ReflectUtils.setFieldValue(data, field, String.join(",", values));
            }
        }
    }

    /**
     * 回滚本行已上传的图片（逐个字段回调 {@link ExcelImageUploader#rollback}）
     *
     * <p>这里刻意吞掉回滚自身的异常、只记 warn：回调在行已经失败之后执行，让清理失败冒出去会把
     * 该行真正的失败原因（校验不通过 / 落库报错）替换成一句存储层的报错，用户看到的原因就错了。
     * 每个字段独立 try，一个字段清理失败不影响其余字段。</p>
     *
     * @param uploaded 本行已写回字段的图片
     */
    private void rollbackUploads(List<UploadedImage> uploaded) {
        for (UploadedImage image : uploaded) {
            try {
                imageUploader.rollback(image.fieldName(), image.value());
            } catch (Exception e) {
                log.warn("Excel 导入失败行回滚图片出错，该图片可能成为孤儿数据: {}={}",
                    image.fieldName(), image.value(), e);
            }
        }
    }

    /**
     * 落库逻辑（新增/更新/跳过由子类决定）
     *
     * @param data   当前行 vo
     * @param rowIdx POI 0-based 行号
     */
    protected abstract void saveData(V data, int rowIdx) throws Exception;

    /**
     * 成功行的展示文案（已带 "N、" 序号），子类可按需覆盖
     *
     * <p>默认「导入成功」。带身份信息的导入（如「身份证 XXX」）建议覆盖以方便定位行。</p>
     */
    protected String formatSuccess(V data, int rowIdx) {
        return "导入成功";
    }

    /**
     * 失败行的展示前缀（已带 "N、" 序号），子类可按需覆盖
     *
     * <p>默认「第N行」。带身份信息的导入（如「身份证 XXX」）建议覆盖以方便定位行。</p>
     */
    protected String formatErrorPrefix(V data, int rowIdx) {
        return "第" + (rowIdx + 1) + "行";
    }

    /**
     * 全部解析完成后清理图片缓存（避免大 Excel 把堆吃满）
     */
    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        pictureMap.clear();
        imageBands.clear();
        log.debug("Excel 解析完成：成功 {} 条，失败 {} 条", successNum, failureNum);
    }

    @Override
    public ExcelResult<V> getExcelResult() {
        return new ExcelResult<>() {

            @Override
            public String getAnalysis() {
                if (failureNum > 0) {
                    failureMsg.insert(0, "很抱歉，导入失败！共 " + failureNum + " 条数据格式不正确，错误如下：");
                    throw new ServiceException(failureMsg.toString());
                }
                successMsg.insert(0, "恭喜您，数据已全部导入成功！共 " + successNum + " 条，数据如下：");
                return successMsg.toString();
            }

            @Override
            public List<V> getList() {
                return null;
            }

            @Override
            public List<String> getErrorList() {
                return null;
            }
        };
    }

    /**
     * 扫描类字段，收集 {@link ExcelImage} 标注的图片列
     *
     * <p>列名取 {@link ExcelProperty#value()} 的第一项；字段没写 {@code @ExcelProperty} 时
     * 与 fastexcel 的取头规则一致，回落到字段名。</p>
     *
     * @param clazz 导入对象类型
     * @return 表头列名 → 字段（无图片列时返回空 Map）
     */
    private static Map<String, Field> resolveImageFields(Class<?> clazz) {
        Map<String, Field> map = new HashMap<>();
        for (Field field : clazz.getDeclaredFields()) {
            if (field.getAnnotation(ExcelImage.class) == null) {
                continue;
            }
            // 字段要接住存图器返回的 OSS ID / URL，只能是 String；写错的代价是每行都报类型转换异常
            if (field.getType() != String.class) {
                throw new ServiceException("Excel 图片列字段必须是 String: "
                    + clazz.getSimpleName() + "#" + field.getName());
            }
            ExcelProperty excelProperty = field.getAnnotation(ExcelProperty.class);
            String headName = excelProperty == null || excelProperty.value().length == 0
                ? field.getName() : excelProperty.value()[0];
            map.put(headName, field);
        }
        return map;
    }
}
