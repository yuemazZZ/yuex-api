package cn.axdxa.biz.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI 模型类型（平台领域分类：对话 / 向量 / 排序 / 图像模型）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Getter
@AllArgsConstructor
public enum AiModelType {

    /**
     * 对话模型
     */
    CHAT("CHAT", "对话模型"),

    /**
     * 向量模型（用于知识库 / RAG 向量化，不参与对话与智能体场景选择）
     */
    EMBEDDING("EMBEDDING", "向量模型"),

    /**
     * 排序模型（用于检索结果重排序，不参与对话与智能体场景选择）
     */
    RERANK("RERANK", "排序模型"),

    /**
     * 图像模型（用于图像生成 / 编辑，不参与对话与智能体场景选择）
     */
    IMAGE("IMAGE", "图像模型");

    /**
     * 模型类型编码
     */
    private final String code;

    /**
     * 模型类型说明
     */
    private final String info;

    /**
     * 根据模型类型编码查找枚举
     *
     * @param code 模型类型编码
     * @return 匹配的枚举；编码为空或未命中时返回 null
     */
    public static AiModelType ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (AiModelType value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
