package cn.yuex.biz.flow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 流程业务类型
 *
 * <p>{@code code} 同时用作流程定义 {@code biz_flow_definition.flow_key} 与流程实例
 * {@code biz_flow_instance.business_type}，且必须与字典 {@code biz_flow_business_type}
 * 的 {@code dict_value} 一致（前端各流程页面的业务类型筛选与回显都走该字典）。</p>
 *
 * <p>新增业务类型时四处同步：本枚举、字典 {@code biz_flow_business_type}、
 * {@code FlowStatusListener} 中对应的状态回写分支，以及 {@code FlowNotifyListener#toBizBusinessType}
 * 中的站内信业务类型映射。</p>
 *
 * @author yuex
 */
@Getter
@AllArgsConstructor
public enum FlowBusinessType {
    /**
     * 承包商审批
     */
    CONTRACTOR("contractor", "承包商审批");

    private final String code;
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
