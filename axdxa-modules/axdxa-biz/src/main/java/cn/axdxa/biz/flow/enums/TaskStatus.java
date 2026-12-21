package cn.axdxa.biz.flow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 流程任务状态
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum TaskStatus {
    /**
     * 待办
     */
    PENDING("0", "待办"),
    /**
     * 已通过
     */
    APPROVED("1", "已通过"),
    /**
     * 已驳回
     */
    REJECTED("2", "已驳回"),
    /**
     * 已转办
     */
    TRANSFERRED("3", "已转办"),
    /**
     * 已撤销
     */
    CANCELED("4", "已撤销"),
    /**
     * 未到达
     */
    NOT_REACHED("5", "未到达"),
    /**
     * 已跳过
     */
    SKIPPED("6", "已跳过");

    private final String code;
    private final String info;

}
