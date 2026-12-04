package cn.yuex.ai.service;

import cn.yuex.ai.domain.vo.AiChatVo;
import cn.yuex.ai.domain.vo.AiReferenceVo;

import java.util.List;

/**
 * AI 流式对话事件监听器
 *
 * <p>把「对话过程」与「SSE 推送」解耦：{@link IAiChatService} 只负责调用模型、落库，
 * 由 Controller 侧的实现（{@code AiSseChatListener}）决定怎么推给前端。
 * 非流式对话传 {@code null} 即可。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
public interface AiChatStreamListener {

    /**
     * 会话已建立（在模型开始输出前回调，前端据此拿到会话ID）
     *
     * @param conversationId 会话ID
     * @param userMessageId  本次提问的消息ID
     */
    default void onConversation(Long conversationId, Long userMessageId) {
    }

    /**
     * 知识库引用（在回答前回调，前端可先展示「参考来源」）
     *
     * @param references 召回结果
     */
    default void onReferences(List<AiReferenceVo> references) {
    }

    /**
     * 增量文本
     *
     * @param delta 本次新增内容
     */
    default void onDelta(String delta) {
    }

    /**
     * 回答完成
     *
     * @param result 完整回答
     */
    default void onDone(AiChatVo result) {
    }

    /**
     * 回答失败
     *
     * @param message 错误提示
     */
    default void onError(String message) {
    }

    /**
     * 连接是否已关闭（前端断开后继续推送没有意义）
     *
     * @return true 已关闭
     */
    default boolean isClosed() {
        return false;
    }

}
