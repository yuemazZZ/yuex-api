package cn.axdxa.biz.flow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 流程节点类型
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum FlowNodeType {
    /**
     * 开始
     */
    START("0", "开始"),
    /**
     * 审批
     */
    APPROVAL("1", "审批"),
    /**
     * 结束
     */
    END("2", "结束");

    private final String code;
    private final String info;

}
