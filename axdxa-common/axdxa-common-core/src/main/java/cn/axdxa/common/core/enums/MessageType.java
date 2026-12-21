package cn.axdxa.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 消息类型
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum MessageType {

    /**
     * 业务消息
     */
    BIZ("1", "业务"),

    /**
     * 流程消息
     */
    FLOW("2", "流程");

    /**
     * 类型编码
     */
    private final String code;

    /**
     * 类型说明
     */
    private final String info;

}
