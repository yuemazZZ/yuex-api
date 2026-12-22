package cn.axdxa.biz.ai.agent.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 智能体输出格式
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Getter
@AllArgsConstructor
public enum AiAgentOutputFormat {

    /** 纯文本 */
    TEXT("TEXT", "文本"),

    /** JSON 结构化输出（需配置 JSON Schema） */
    JSON("JSON", "JSON 结构化");

    /**
     * 格式编码
     */
    private final String code;

    /**
     * 格式说明
     */
    private final String info;

    /**
     * 根据编码查找枚举
     *
     * @param code 格式编码
     * @return 匹配的枚举；未命中返回 null
     */
    public static AiAgentOutputFormat ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (AiAgentOutputFormat value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
