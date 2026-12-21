package cn.axdxa.common.excel.handler;

import cn.idev.excel.annotation.write.style.ColumnWidth;
import cn.idev.excel.constant.OrderConstant;
import cn.idev.excel.metadata.Head;
import cn.idev.excel.write.style.column.AbstractHeadColumnWidthStyleStrategy;

/**
 * Excel 固定列宽写出处理器 —— 让 {@link ColumnWidth} 真正生效
 *
 * <p><b>为什么需要它</b>：{@code ExcelUtil.exportExcel} 总会注册
 * {@code LongestMatchColumnWidthStyleStrategy}，而它会按「单元格内容的字节长度」重算列宽，
 * 于是字段上写的 {@code @ColumnWidth(40)} 被覆盖成「表头/内容有多长就多宽」——
 * 空模板（只有表头）尤其明显：列宽 = 表头文字长度，用户要在里面填长文本的列被压得很窄。</p>
 *
 * <p><b>怎么用</b>：字段（或类）上标 {@code @ColumnWidth(n)}（n 为字符数），
 * 导出时把本处理器注册进去：</p>
 *
 * <pre>
 * ExcelUtil.exportExcel(list, "检查表导入模板", BizCheckListImportVo.class, response,
 *     new ExcelColumnWidthWriteHandler());
 * </pre>
 *
 * <p>表头行高不必用处理器：{@code @HeadRowHeight(n)} 在本项目里是原生生效的（没有任何内置处理器
 * 去改行高），直接标在类上即可。</p>
 *
 * <p><b>为什么还要覆写 {@link #order()}</b>：只靠「注册在内置处理器之后」并不够 —— 实测把本处理器
 * 按默认顺序（0）注册进去，写出的 xlsx 里列宽仍是按内容算出的值（表头 5 个字 → 15）；把 order 抬到
 * {@code FILL_STYLE} 这一档才真正覆盖成功。处理器链是按 order 分桶后拼接的，同档内才看注册顺序，
 * 而按内容算宽的策略不止出现一次，默认档里本处理器夹在它们中间。</p>
 *
 * <p>只在表头行与首个数据行上设宽度（继承自 {@code AbstractHeadColumnWidthStyleStrategy} 的判据），
 * 没标注解的列一律不干预；数据行更长的列仍由内容策略决定，所以它不会把「按内容撑开的导出」也钉死。</p>
 *
 * @author axdxa
 * @see ColumnWidth
 */
public class ExcelColumnWidthWriteHandler extends AbstractHeadColumnWidthStyleStrategy {

    /**
     * 处理器顺序：取框架的「样式写入」这一档，保证晚于按内容算宽的策略执行（见类注释）
     *
     * @return 处理器顺序
     */
    @Override
    public int order() {
        return OrderConstant.FILL_STYLE;
    }

    /**
     * 取该列注解声明的宽度
     *
     * @param head        列头元数据（非注解表头时为 null）
     * @param columnIndex 列下标
     * @return 注解声明的列宽（字符数）；该列没标 {@link ColumnWidth} 时返回 null（不干预）
     */
    @Override
    protected Integer columnWidth(Head head, Integer columnIndex) {
        if (head == null || head.getColumnWidthProperty() == null) {
            return null;
        }
        return head.getColumnWidthProperty().getWidth();
    }
}
