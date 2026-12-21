package cn.axdxa.biz.flow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 流程实例状态
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum FlowInstanceStatus {
    /**
     * 进行中
     */
    RUNNING("0", "进行中"),
    /**
     * 已通过
     */
    APPROVED("1", "已通过"),
    /**
     * 已驳回（仅表示「驳回至开始节点、退回发起人」的终态，实例保留；驳回至审批节点时实例保持进行中）
     */
    REJECTED("2", "已驳回"),
    /**
     * 已撤销
     */
    CANCELED("3", "已撤销");

    private final String code;
    private final String info;

}
