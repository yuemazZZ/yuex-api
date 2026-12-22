package cn.axdxa.biz.ai.agent.open;

import cn.axdxa.common.core.service.ai.AiAgentStreamEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

/**
 * SSE 输出辅助：把智能体事件流（Flow.Publisher）转成 SseEmitter 事件
 *
 * <p>事件名固定为 {@code message}，data 为 JSON；正常结束发送完成信号，客户端断开时取消订阅。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
public final class AgentOpenStreamSupport {

    /** SSE 连接超时（毫秒），略大于单次模型调用总超时，避免连接先被容器断开 */
    public static final long STREAM_TIMEOUT_MS = 120_000L;

    /**
     * 工具类私有构造
     */
    private AgentOpenStreamSupport() {
        throw new UnsupportedOperationException("工具类不允许实例化");
    }

    /**
     * 把事件流转发到 SSE 连接
     *
     * @param publisher 事件流发布者
     * @param emitter   SSE 连接
     * @param mapper    把事件转为可序列化 data 的映射器
     * @param <T>       data 类型
     */
    public static <T> void pump(Flow.Publisher<AiAgentStreamEvent> publisher, SseEmitter emitter,
                                Function<AiAgentStreamEvent, T> mapper) {
        AtomicBoolean closed = new AtomicBoolean(false);
        publisher.subscribe(new Flow.Subscriber<>() {
            /** 订阅句柄 */
            private Flow.Subscription subscription;

            @Override
            public void onSubscribe(Flow.Subscription s) {
                this.subscription = s;
                s.request(Long.MAX_VALUE);
            }

            @Override
            public void onNext(AiAgentStreamEvent event) {
                if (closed.get()) {
                    return;
                }
                try {
                    emitter.send(SseEmitter.event().name("message").data(mapper.apply(event)));
                } catch (IOException e) {
                    // 客户端已断开：取消订阅，让运行时尽快结束上游调用并记录运行失败
                    closed.set(true);
                    if (subscription != null) {
                        subscription.cancel();
                    }
                }
            }

            @Override
            public void onError(Throwable t) {
                if (closed.compareAndSet(false, true)) {
                    try {
                        emitter.completeWithError(t);
                    } catch (Exception ignored) {
                        // 连接可能已失效
                    }
                }
            }

            @Override
            public void onComplete() {
                if (closed.compareAndSet(false, true)) {
                    try {
                        emitter.complete();
                    } catch (Exception ignored) {
                        // 连接可能已失效
                    }
                }
            }
        });
        emitter.onCompletion(() -> closed.set(true));
        emitter.onTimeout(() -> {
            closed.set(true);
            emitter.complete();
        });
    }
}
