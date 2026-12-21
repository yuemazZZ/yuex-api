package cn.axdxa.biz.flow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 流程业务类型
 *
 * <p>当前模板未接入流程业务类型，枚举值已清空、保留字段骨架；
 * 接入业务时在此补充枚举值（{@code code} 同时用作流程定义 {@code biz_flow_definition.flow_key}
 * 与流程实例 {@code biz_flow_instance.business_type}，且必须与字典
 * {@code biz_flow_business_type} 的 {@code dict_value} 一致）。</p>
 *
 * <p>新增业务类型时四处同步：本枚举、字典 {@code biz_flow_business_type}、
 * {@code FlowStatusListener} 中对应的状态回写分支，以及 {@code FlowNotifyListener#toBizBusinessType}
 * 中的站内信业务类型映射。</p>
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum FlowBusinessType {

    ;

    /**
     * 类型编码
     */
    private final String code;

    /**
     * 类型说明
     */
    private final String info;

    /**
     * 按 code 查找流程业务类型
     *
     * @param code 流程业务类型编码（biz_flow_instance.business_type）
     * @return 匹配的枚举；未匹配到返回 null
     */
    public static FlowBusinessType ofCode(String code) {
        for (FlowBusinessType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }

}
