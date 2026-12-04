package cn.yuex.ai.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * AI 对话线程池配置
 *
 * <p>流式对话是长连接，必须在独立线程里读模型 SSE 再转发给前端，不能占用 Web 请求线程。
 * 单独一个池而不是复用 Spring 的 {@code applicationTaskExecutor}，是为了避免长任务把
 * 站内信、异步日志等短任务饿死。</p>
 *
 * <p>队列用 {@link SynchronousQueue}（不排队，直接交给新线程），线程数打满后由
 * {@link ThreadPoolExecutor.AbortPolicy} 拒绝，由调用方捕获后明确提示「稍后再试」。
 * 不使用 {@code CallerRunsPolicy}：它会把整个流式任务回退到 Web 请求线程执行，
 * 此时 Controller 还没返回 {@link org.springframework.web.servlet.mvc.method.annotation.SseEmitter}，
 * 会把流式响应退化成同步阻塞。</p>
 *
 * <p>Bean 类型刻意声明为具体的 {@link ThreadPoolExecutor} 而不是 {@code ExecutorService}：
 * 后者在 Spring 容器里可能还有其他实现（如任务执行器），按接口注入会有歧义。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Slf4j
@Configuration
public class AiExecutorConfig {

    /**
     * AI 流式对话线程池
     *
     * @return 线程池（应用关闭时自动 shutdown）
     */
    @Bean(name = "aiChatExecutor", destroyMethod = "shutdown")
    public ThreadPoolExecutor aiChatExecutor() {
        AtomicInteger seq = new AtomicInteger(1);
        ThreadFactory threadFactory = runnable -> {
            Thread thread = new Thread(runnable, "ai-chat-" + seq.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        };
        return new ThreadPoolExecutor(
            4,
            32,
            60L,
            TimeUnit.SECONDS,
            new SynchronousQueue<>(),
            threadFactory,
            new ThreadPoolExecutor.AbortPolicy()
        );
    }

}
