package cn.axdxa.biz.flow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 审批方式
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum ApproveMode {
    /**
     * 单人
     */
    SINGLE("single", "单人"),
    /**
     * 会签
     */
    ALL("all", "会签"),
    /**
     * 或签
     */
    ANY("any", "或签");

    private final String code;
    private final String info;

}
