package cn.yuex.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI 消息角色
 *
 * <p>取值与 OpenAI 兼容协议的 role 字段一致，直接透传给模型。</p>
 *
 * @author yuex
 */
@Getter
@AllArgsConstructor
public enum AiMessageRole {

    /**
     * 系统提示词（不入库，仅组装请求时使用）
     */
    SYSTEM("system", "系统"),

    /**
     * 用户提问
     */
    USER("user", "用户"),

    /**
     * 助手回答
     */
    ASSISTANT("assistant", "助手");

    /**
     * 协议角色标识
     */
    private final String code;

    /**
     * 中文描述
     */
    private final String info;

}
