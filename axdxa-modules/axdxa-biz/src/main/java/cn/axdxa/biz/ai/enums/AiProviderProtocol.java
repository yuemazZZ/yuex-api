package cn.axdxa.biz.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI 供应商协议（适配器类型）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Getter
@AllArgsConstructor
public enum AiProviderProtocol {

    /**
     * OpenAI 兼容协议
     */
    OPENAI_COMPATIBLE("OPENAI_COMPATIBLE", "OpenAI 兼容协议");

    /**
     * 协议编码
     */
    private final String code;

    /**
     * 协议说明
     */
    private final String info;

    /**
     * 根据协议编码查找枚举
     *
     * @param code 协议编码
     * @return 匹配的枚举；编码为空或未命中时返回 null
     */
    public static AiProviderProtocol ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (AiProviderProtocol value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
