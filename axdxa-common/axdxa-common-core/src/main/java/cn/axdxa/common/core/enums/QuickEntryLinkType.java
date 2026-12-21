package cn.axdxa.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 常用功能跳转类型
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum QuickEntryLinkType {

    /**
     * 站内路由
     */
    ROUTE("0", "站内路由"),

    /**
     * 外链
     */
    EXTERNAL("1", "外链");

    /**
     * 类型编码
     */
    private final String code;

    /**
     * 类型说明
     */
    private final String info;

}
