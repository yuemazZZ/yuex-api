package cn.axdxa.biz.ai.agent.async;

import cn.axdxa.biz.ai.config.AiProperties;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 智能体流式（SSE）执行专用有界线程池
 *
 * <p>替代每个 SSE 连接 new Thread 的做法：最多 stream-max-threads 个平台线程、排队 stream-queue-capacity 个，
 * 超过直接拒绝（调用方收到 AGENT_BUSY 的 SSE error 事件），避免流式请求把线程数打爆。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Component
public class AiAgentStreamExecutor {

    /** 有界线程池 */
    private final ThreadPoolExecutor executor;

    /**
     * 按配置初始化线程池
     *
     * @param aiProperties AI 配置
     */
    public AiAgentStreamExecutor(AiProperties aiProperties) {
        int maxThreads = Math.max(1, aiProperties.getStreamMaxThreads());
        int queueCapacity = Math.max(0, aiProperties.getStreamQueueCapacity());
        AtomicInteger seq = new AtomicInteger();
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable, "ai-agent-stream-" + seq.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        this.executor = new ThreadPoolExecutor(maxThreads, maxThreads, 60L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(Math.max(1, queueCapacity)), factory, new ThreadPoolExecutor.AbortPolicy());
    }

    /**
     * 提交流式任务
     *
     * @param task 任务
     * @return true 已提交；false 队列已满 / 线程池已关闭（调用方负责回错误事件）
     */
    public boolean submit(Runnable task) {
        try {
            executor.execute(task);
            return true;
        } catch (RejectedExecutionException e) {
            return false;
        }
    }

    /**
     * 关闭线程池
     */
    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
