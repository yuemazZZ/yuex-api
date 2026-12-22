package cn.axdxa.biz.ai.gateway;

/**
 * 模型流式输出回调（按到达顺序接收新增文本片段）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@FunctionalInterface
public interface AiChatStreamListener {

    /**
     * 收到一段新增文本
     *
     * @param delta 本次新增文本（非空）
     */
    void onDelta(String delta);
}
