package cn.axdxa.biz.flow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 审批人类型
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum ApproverType {
    /**
     * 指定成员
     */
    USER("user", "指定成员"),
    /**
     * 指定角色
     */
    ROLE("role", "指定角色"),
    /**
     * 表达式
     */
    EXPR("expr", "表达式");

    private final String code;
    private final String info;

}
