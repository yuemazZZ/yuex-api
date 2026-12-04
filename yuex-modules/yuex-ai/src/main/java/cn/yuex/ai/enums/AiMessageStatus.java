package cn.yuex.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI 消息状态
 *
 * @author yuex
 */
@Getter
@AllArgsConstructor
public enum AiMessageStatus {

    /**
     * 成功（正常回答）
     */
    SUCCESS("0", "成功"),

    /**
     * 失败（模型调用异常，或客户端提前断开只落库了部分内容）
     */
    FAILED("1", "失败");

    /**
     * 状态编码
     */
    private final String code;

    /**
     * 中文描述
     */
    private final String info;

}
