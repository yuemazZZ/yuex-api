package cn.axdxa.biz.flow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 流程历史操作类型
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum HistoryAction {
    /**
     * 发起
     */
    SUBMIT("submit", "发起"),
    /**
     * 重新提交
     */
    RESUBMIT("resubmit", "重新提交"),
    /**
     * 通过
     */
    APPROVE("approve", "通过"),
    /**
     * 驳回
     */
    REJECT("reject", "驳回"),
    /**
     * 转办
     */
    TRANSFER("transfer", "转办"),
    /**
     * 撤销
     */
    CANCEL("cancel", "撤销");

    private final String code;
    private final String info;

}
