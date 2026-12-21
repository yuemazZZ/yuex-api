package cn.axdxa.common.excel.annotation;

import cn.axdxa.common.core.utils.StringUtils;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 字典格式化
 *
 * @author Lion Li
 */
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
public @interface ExcelDictFormat {

    /**
     * 如果是字典类型，请设置字典的type值 (如: sys_user_sex)
     */
    String dictType() default "";

    /**
     * 读取内容转表达式 (如: 0=男,1=女,2=未知)
     */
    String readConverterExp() default "";

    /**
     * 分隔符，读取字符串组内容
     */
    String separator() default StringUtils.SEPARATOR;

    /**
     * 是否在导出件 / 导入模板的该列上生成下拉框与数据校验，默认 true
     *
     * <p>多选字段（库里存逗号分隔的多个字典值，如 {@code biz_check_list.check_category}）
     * 必须显式置为 false：Excel 的序列校验只支持单选，生成出来的下拉点一下会把整格替换成单个值、
     * 丢掉其它值，手打的 {@code "日常排查,季节性排查"} 又会被 STOP 错误框拦下 —— 提示与实际要求相反。
     * 关掉后 {@code dictType} 的翻译能力不受影响（导出把值翻成标签、导入把标签翻回值照旧），
     * 列的填写说明改用 {@link ExcelNotation} 批注来写。</p>
     */
    boolean dropdown() default true;

}
