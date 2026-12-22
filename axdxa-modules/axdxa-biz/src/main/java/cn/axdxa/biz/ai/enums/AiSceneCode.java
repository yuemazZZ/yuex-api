package cn.axdxa.biz.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI 模型应用场景编码（后端枚举作为校验依据；字典 biz_ai_scene_code 仅用于管理端回显）
 *
 * <p>每个场景只接受一种模型类型：对话场景使用 CHAT，其余场景分别对应向量、排序与图像模型。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Getter
@AllArgsConstructor
public enum AiSceneCode {

    /**
     * 客户端对话
     */
    CLIENT_CHAT("client_chat", "客户端对话", AiModelType.CHAT),

    /**
     * 智能体
     */
    AGENT("agent", "智能体", AiModelType.CHAT),

    /**
     * 向量化（知识库 / RAG 检索）
     */
    EMBEDDING("embedding", "向量化", AiModelType.EMBEDDING),

    /**
     * 重排序（检索结果重排）
     */
    RERANK("rerank", "重排序", AiModelType.RERANK),

    /**
     * 图像生成（图像生成 / 编辑）
     */
    IMAGE("image", "图像生成", AiModelType.IMAGE);

    /**
     * 场景编码
     */
    private final String code;

    /**
     * 场景名称
     */
    private final String info;

    /**
     * 该场景允许挂载的模型类型
     */
    private final AiModelType modelType;

    /**
     * 根据场景编码查找枚举
     *
     * @param code 场景编码
     * @return 匹配的枚举；编码为空或未命中时返回 null
     */
    public static AiSceneCode ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (AiSceneCode value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
