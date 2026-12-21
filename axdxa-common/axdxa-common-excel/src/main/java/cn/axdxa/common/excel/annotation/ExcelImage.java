package cn.axdxa.common.excel.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Excel 图片列注解
 *
 * <p>标注在导入 / 导出对象的字段上，声明该列不写文本、改在单元格内嵌图片。字段本身仍是普通
 * 字符串（OSS ID、图片 URL 等定位信息）：导出时由 {@link cn.axdxa.common.excel.core.ExcelImageResolver}
 * 解析成图片字节画进单元格，导入时由 {@link cn.axdxa.common.excel.core.ExcelImageUploader}
 * 存图后回填 —— 本注解不关心图片存在哪，excel 模块也不依赖任何具体存储。</p>
 *
 * <p>两侧都要配套实现，只加注解不配套会静默退化成普通文本列：</p>
 * <ul>
 *     <li><b>导出</b>：注册 {@link cn.axdxa.common.excel.handler.ExcelImageWriteHandler}
 *     （见 {@code ExcelUtil#exportExcel(..., WriteHandler...)}），否则把 OSS ID 直接写进单元格。</li>
 *     <li><b>导入</b>：继承 {@link cn.axdxa.common.excel.core.ExcelImageImportListener}，
 *     否则该列在单元格里是图片、按文本绑定只会读到 null（列名取 {@code @ExcelProperty}，
 *     字段类型必须是 String）。</li>
 * </ul>
 *
 * <p>字段值为空、或解析不出图片时，单元格留空（不会回退成写原始文本）；取不到图时导出侧留空、
 * 导入侧字段保持 null。图片按单元格四边留 {@code 2} 磅内边距铺满，尺寸由 {@link #columnWidth()}
 * 与 {@link #rowHeight()} 控制，仅导出侧生效。取值器返回多张图时按 {@link #columns()} 横向排：
 * 一行排满 {@code columns} 张再换行，行高按行数放大。导入侧对称：取「表头合并区」这一整段列里
 * 该行的全部图片（浮动图片与 WPS / Excel 365 的「嵌入单元格」图片都认），逐张存图后返回值
 * 以英文逗号拼接写回字段。</p>
 *
 * @author axdxa
 * @see cn.axdxa.common.excel.handler.ExcelImageWriteHandler
 * @see cn.axdxa.common.excel.core.ExcelImageResolver
 * @see cn.axdxa.common.excel.core.ExcelImageUploader
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
public @interface ExcelImage {

    /**
     * 列宽（字符数，1 字符 ≈ 7 像素）
     *
     * <p>默认 23 字符 ≈ 165 像素，与 {@link #rowHeight()} 的 80 磅 ≈ 106 像素配平后
     * 约为 1.55，接近身份证 85.6×54mm 的比例（1.585），图片不会被明显拉伸。</p>
     */
    int columnWidth() default 23;

    /**
     * 行高（磅，1 磅 ≈ 1.333 像素）
     *
     * <p>同一行存在多列图片时取各列的最大值，避免小图列的配置把大图列压扁。</p>
     */
    int rowHeight() default 80;

    /**
     * 横向占用的 Excel 列数（表头合并跨度），默认 1
     *
     * <p>大于 1 时导出把该列画成「{@code columns} 列宽」的表头合并区，图片从左到右排，
     * 一行排满再换行，行高按行数放大；导入按表头的合并区域取该行区间内的<b>全部图片</b>
     * （不要求图片落在某一格上，浮动的、WPS / Excel 365 嵌入单元格的都算），按从左到右、
     * 先上后下的顺序逐张存图，返回值用英文逗号拼接写回字段。</p>
     *
     * <p>⚠️ 该字段必须是<b>最后一个</b> {@code @ExcelProperty} 列：fastexcel 不为占位列写单元格，
     * 后面还有列时图片会叠到它们上面，故构造 {@code ExcelImageWriteHandler} 时直接抛
     * {@code ServiceException}。</p>
     */
    int columns() default 1;
}
