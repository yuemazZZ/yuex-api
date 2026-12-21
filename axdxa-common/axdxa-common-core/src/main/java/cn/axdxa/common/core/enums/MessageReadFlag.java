package cn.axdxa.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 消息已读状态（对应字典 sys_message_read_flag）
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum MessageReadFlag {

    /**
     * 未读
     */
    UNREAD("0", "未读"),

    /**
     * 已读
     */
    READ("1", "已读");

    /**
     * 状态编码
     */
    private final String code;

    /**
     * 状态说明
     */
    private final String info;

}
