package cn.axdxa.common.core.validate.dicts;

import cn.axdxa.common.core.service.DictService;
import cn.axdxa.common.core.utils.SpringUtils;
import cn.axdxa.common.core.utils.StringUtils;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * 自定义字典值校验器
 *
 * @author AprilWind
 */
public class DictPatternValidator implements ConstraintValidator<DictPattern, String> {

    /**
     * 字典类型
     */
    private String dictType;

    /**
     * 分隔符
     */
    private String separator = ",";

    /**
     * 初始化校验器，提取注解上的字典类型
     *
     * @param annotation 注解实例
     */
    @Override
    public void initialize(DictPattern annotation) {
        this.dictType = annotation.dictType();
        if (StringUtils.isNotBlank(annotation.separator())) {
            this.separator = annotation.separator();
        }
    }

    /**
     * 校验字段值是否为指定字典类型中的合法值
     *
     * <p>空值放行：本注解只管「填了的话得是字典里的值」，字段必填与否由 {@code @NotBlank} 表达
     * （可选的多选字典字段留空是合法的，旧逻辑在这里直接判失败，可选字段一留空就报「取值无效」）。</p>
     *
     * @param value   被校验的字段值
     * @param context 校验上下文（可用于构建错误信息）
     * @return true 表示校验通过（空值或合法字典值），false 表示不通过
     */
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (StringUtils.isBlank(value)) {
            return true;
        }
        if (StringUtils.isBlank(dictType)) {
            return false;
        }
        String dictLabel = SpringUtils.getBean(DictService.class).getDictLabel(dictType, value, separator);
        return StringUtils.isNotBlank(dictLabel);
    }

}
