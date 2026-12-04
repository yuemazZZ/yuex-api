package cn.yuex.ai.controller.support;

import cn.yuex.ai.client.StreamAbortedException;
import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.domain.vo.AiChatVo;
import cn.yuex.ai.domain.vo.AiReferenceVo;
import cn.yuex.ai.service.AiChatStreamListener;
import cn.yuex.common.core.utils.StringUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AI 流式对话的 SSE 监听器
 *
 * <p>把对话服务回调的事件转成 SSE：{@code conversation} → {@code reference} → 多个 {@code delta}
 * → {@code done}；出错时推 {@code error}。连接已关闭（前端断开/超时）后继续推送会抛
 * {@link StreamAbortedException}，对话服务据此停止读取模型输出并落库已生成内容。</p>
 *
 * <p>事件数据都是 JSON（{@code data:{"...":...}}），前端按事件名分发即可；
 * 不用纯文本 data 是为了让引用列表、token 用量等结构化数据一次带出。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Slf4j
public class AiSseChatListener implements AiChatStreamListener {

    /**
     * SSE 连接
     */
    private final SseEmitter emitter;

    /**
     * 连接是否已关闭（前端断开、超时、完成）
     */
    private final AtomicBoolean closed = new AtomicBoolean(false);

    /**
     * 构造监听器
     *
     * @param emitter SSE 连接
     */
    public AiSseChatListener(SseEmitter emitter) {
        this.emitter = emitter;
    }

    /**
     * 会话已建立
     *
     * @param conversationId 会话ID
     * @param userMessageId  提问消息ID
     */
    @Override
    public void onConversation(Long conversationId, Long userMessageId) {
        Map<String, Object> payload = new LinkedHashMap<>(2);
        payload.put("conversationId", conversationId);
        payload.put("userMessageId", userMessageId);
        send(AiConstants.SSE_EVENT_CONVERSATION, payload);
    }

    /**
     * 知识库引用
     *
     * @param references 召回结果
     */
    @Override
    public void onReferences(List<AiReferenceVo> references) {
        if (references == null || references.isEmpty()) {
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<>(1);
        payload.put("references", references);
        send(AiConstants.SSE_EVENT_REFERENCE, payload);
    }

    /**
     * 增量文本
     *
     * @param delta 新增内容
     */
    @Override
    public void onDelta(String delta) {
        send(AiConstants.SSE_EVENT_DELTA, Map.of("content", delta));
    }

    /**
     * 回答完成
     *
     * @param result 完整回答
     */
    @Override
    public void onDone(AiChatVo result) {
        send(AiConstants.SSE_EVENT_DONE, result);
    }

    /**
     * 回答失败（连接已断时静默丢弃，避免二次异常掩盖真正的错误）
     *
     * @param message 错误提示
     */
    @Override
    public void onError(String message) {
        try {
            send(AiConstants.SSE_EVENT_ERROR,
                Map.of("message", StringUtils.defaultIfBlank(message, "AI 服务异常，请稍后重试")));
        } catch (Exception e) {
            log.debug("推送 AI 错误事件失败（连接可能已断开）：{}", e.getMessage());
        }
    }

    /**
     * 连接是否已关闭
     *
     * @return true 已关闭
     */
    @Override
    public boolean isClosed() {
        return closed.get();
    }

    /**
     * 关闭连接（幂等，可被超时/错误/完成回调重复调用）
     */
    public void close() {
        if (closed.compareAndSet(false, true)) {
            try {
                emitter.complete();
            } catch (Exception e) {
                log.debug("关闭 SSE 连接失败：{}", e.getMessage());
            }
        }
    }

    /**
     * 推送一个 SSE 事件
     *
     * @param event   事件名
     * @param payload 事件数据（序列化为 JSON）
     */
    private void send(String event, Object payload) {
        if (closed.get()) {
            throw new StreamAbortedException("SSE 连接已关闭");
        }
        try {
            emitter.send(SseEmitter.event()
                .name(event)
                .data(payload, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            closed.set(true);
            throw new StreamAbortedException("SSE 连接已断开：" + e.getMessage());
        }
    }

}
