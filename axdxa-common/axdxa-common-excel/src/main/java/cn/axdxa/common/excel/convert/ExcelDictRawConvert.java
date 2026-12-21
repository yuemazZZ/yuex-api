package cn.axdxa.common.excel.convert;

import cn.hutool.core.convert.Convert;
import cn.idev.excel.metadata.GlobalConfiguration;
import cn.idev.excel.metadata.data.ReadCellData;
import cn.idev.excel.metadata.property.ExcelContentProperty;
import cn.axdxa.common.core.utils.StringUtils;

/**
 * 字典格式化转换处理（认不得的标签保留原文）
 *
 * <p>与 {@link ExcelDictConvert} 的唯一差别在导入方向：字典里查不到的标签不再静默转成空串，
 * 而是原样留在字段里，让导入监听器能分辨「没填」与「填错了」并逐个报错 ——
 * 父类把两者都变成空串，可选列填错时会被当作没填静默落库。</p>
 *
 * <p>用法：导入对象（{@code XxxImportVo}）上把 {@code converter = ExcelDictConvert.class}
 * 换成 {@link ExcelDictRawConvert}，监听器里再用 {@code DictService#getDictLabel} 反查：
 * 查得回说明字段里已是字典值，查不回就是用户填错的原文，按行抛 {@code ServiceException} 即可。
 * 多选（逗号串）列不适用：部分认不得时整串非空，本类分辨不出，需要校验的只能自行 split 后逐个比对。</p>
 *
 * @author axdxa
 */
public class ExcelDictRawConvert extends ExcelDictConvert {

    @Override
    public Object convertToJavaData(ReadCellData<?> cellData, ExcelContentProperty contentProperty, GlobalConfiguration globalConfiguration) {
        Object value = super.convertToJavaData(cellData, contentProperty, globalConfiguration);
        if (StringUtils.isNotBlank(Convert.toStr(value))) {
            return value;
        }
        // 转换结果为空而单元格里有字 = 标签认不得，保留原文交给监听器识别（数字单元格没有 stringValue，反取数值）
        String raw = cellData.getStringValue();
        if (StringUtils.isBlank(raw) && cellData.getNumberValue() != null) {
            raw = Convert.toStr(cellData.getNumberValue());
        }
        return StringUtils.isNotBlank(raw) ? raw : value;
    }
}
