package cn.axdxa.biz.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI 供应商/模型启停状态
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Getter
@AllArgsConstructor
public enum AiStatus {

    /**
     * 启用
     */
    ENABLED("0", "启用"),

    /**
     * 停用
     */
    DISABLED("1", "停用");

    /**
     * 状态编码
     */
    private final String code;

    /**
     * 状态说明
     */
    private final String info;

    /**
     * 根据状态编码查找枚举
     *
     * @param code 状态编码（0启用 1停用）
     * @return 匹配的枚举；编码为空或未命中时返回 null
     */
    public static AiStatus ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (AiStatus value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
