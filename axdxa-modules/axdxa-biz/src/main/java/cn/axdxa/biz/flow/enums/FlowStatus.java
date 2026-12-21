package cn.axdxa.biz.flow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 流程定义状态
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum FlowStatus {
    /**
     * 启用
     */
    ENABLED("0", "启用"),
    /**
     * 停用
     */
    DISABLED("1", "停用");

    private final String code;
    private final String info;

}
