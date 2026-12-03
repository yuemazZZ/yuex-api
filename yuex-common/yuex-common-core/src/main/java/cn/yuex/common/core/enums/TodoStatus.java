package cn.yuex.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 待办状态
 *
 * @author yuex
 */
@Getter
@AllArgsConstructor
public enum TodoStatus {

    /**
     * 未办
     */
    PENDING("0", "未办"),

    /**
     * 已办
     */
    DONE("1", "已办");

    /**
     * 状态编码
     */
    private final String code;

    /**
     * 状态说明
     */
    private final String info;

}
