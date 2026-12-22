package cn.axdxa.biz.ai.agent.async;

import cn.axdxa.biz.ai.agent.domain.AiAgentTask;
import cn.axdxa.biz.ai.agent.domain.dto.AiAgentCallContext;
import cn.axdxa.biz.ai.agent.domain.dto.AiAgentOpenRequest;
import cn.axdxa.biz.ai.agent.enums.AiAgentCallerType;
import cn.axdxa.biz.ai.agent.service.AiAgentTaskService;
import cn.axdxa.biz.ai.agent.service.IAiAgentRuntime;
import cn.axdxa.biz.ai.config.AiProperties;
import cn.axdxa.common.core.service.ai.AiAgentErrorCode;
import cn.axdxa.common.core.service.ai.AiAgentInvokeException;
import cn.axdxa.common.core.service.ai.AiAgentInvokeRequest;
import cn.axdxa.common.core.service.ai.AiAgentInvokeResult;
import cn.axdxa.common.json.utils.JsonUtils;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 智能体异步任务消费者
 *
 * <p>单实例内一个轮询线程按 QUEUED 顺序领取任务（CAS 防多实例重复领取），投递到固定并发的工作线程池执行；
 * 队列总数由 AiAgentTaskService 在提交时限制（async-queue-limit）。执行复用 IAiAgentRuntime，因此
 * 模型并发闸门、会话串行锁、运行记录、错误码与同步调用一致。另定期把失联的 RUNNING 任务回收为 FAILED。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiAgentTaskWorker {

    /** 异步任务服务 */
    private final AiAgentTaskService taskService;

    /** 智能体运行时 */
    private final IAiAgentRuntime runtime;

    /** AI 配置 */
    private final AiProperties aiProperties;

    /** 当前正在执行的任务数 */
    private final AtomicInteger activeCount = new AtomicInteger();

    /** 任务轮询调度器 */
    private ScheduledExecutorService poller;

    /** 任务执行线程池 */
    private ExecutorService executor;

    /** 上次回收失联任务时间 */
    private volatile long lastRecoverAt = 0L;

    /**
     * 启动轮询与工作线程池
     */
    @PostConstruct
    public void start() {
        if (!aiProperties.isAsyncWorkerEnabled()) {
            log.info("AI 智能体异步任务消费者已禁用（axdxa.ai.async-worker-enabled=false）");
            return;
        }
        int concurrency = Math.max(1, aiProperties.getAsyncWorkerConcurrency());
        AtomicInteger seq = new AtomicInteger();
        executor = Executors.newFixedThreadPool(concurrency, r -> {
            Thread t = new Thread(r, "ai-agent-task-" + seq.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
        poller = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ai-agent-task-poller");
            t.setDaemon(true);
            return t;
        });
        long interval = Math.max(100L, aiProperties.getAsyncPollIntervalMs());
        poller.scheduleWithFixedDelay(this::poll, 0L, interval, TimeUnit.MILLISECONDS);
    }

    /**
     * 停止轮询与工作线程池
     */
    @PreDestroy
    public void stop() {
        if (poller != null) {
            poller.shutdownNow();
        }
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    /**
     * 轮询领取任务（只在有空闲工作线程时领取，避免预占任务后排队）
     */
    private void poll() {
        try {
            int concurrency = Math.max(1, aiProperties.getAsyncWorkerConcurrency());
            // 定期回收失联任务（默认 1 分钟检查一次，阈值 async-stale-minutes）
            long now = System.currentTimeMillis();
            if (now - lastRecoverAt > 60_000L) {
                lastRecoverAt = now;
                int recovered = taskService.recoverStaleRunning(Math.max(1, aiProperties.getAsyncStaleMinutes()));
                if (recovered > 0) {
                    log.warn("回收失联 RUNNING 异步任务 {} 个", recovered);
                }
            }
            while (activeCount.get() < concurrency) {
                AiAgentTask task = taskService.claimNext();
                if (task == null) {
                    break;
                }
                activeCount.incrementAndGet();
                try {
                    executor.execute(() -> {
                        try {
                            execute(task);
                        } finally {
                            activeCount.decrementAndGet();
                        }
                    });
                } catch (RejectedExecutionException e) {
                    activeCount.decrementAndGet();
                    taskService.markFailed(task.getTaskId(), AiAgentErrorCode.AGENT_BUSY, "异步任务工作线程池已满，请重试", null);
                }
            }
        } catch (Exception e) {
            // 轮询异常不能终止调度器；打印后等下一轮
            log.error("AI 智能体异步任务轮询异常", e);
        }
    }

    /**
     * 执行单个任务：反序列化请求 → 调运行时 → 写回成功 / 失败
     *
     * @param task 已领取的任务
     */
    private void execute(AiAgentTask task) {
        try {
            if (task.getRequestJson() == null || task.getRequestJson().isBlank()) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "异步任务请求体为空");
            }
            AiAgentOpenRequest body;
            try {
                body = JsonUtils.parseObject(task.getRequestJson(), AiAgentOpenRequest.class);
            } catch (Exception e) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "异步任务请求体不是合法 JSON");
            }
            if (body == null) {
                body = new AiAgentOpenRequest();
            }
            AiAgentInvokeRequest request = AiAgentInvokeRequest.builder()
                .agentCode(task.getAgentCode())
                .variables(body.getVariables())
                .requestedModelCode(body.getRequestedModelCode())
                .bizKey(body.getBizKey())
                .sessionKey(body.getSessionKey())
                .endUser(body.getEndUser())
                .userType(body.getUserType())
                .requestId(task.getRequestId())
                .callerName(task.getCallerName())
                .build();
            AiAgentCallContext context = AiAgentCallContext.builder()
                .callerType(AiAgentCallerType.HTTP)
                .callerId(task.getCallerId())
                .callerName(task.getCallerName())
                .build();
            AiAgentInvokeResult result = runtime.invoke(request, context);
            taskService.markSuccess(task.getTaskId(), result);
        } catch (AiAgentInvokeException e) {
            taskService.markFailed(task.getTaskId(), e.getErrorCode(), e.getMessage(), e.getRunId());
        } catch (Exception e) {
            log.error("AI 智能体异步任务执行异常，taskId={}, agentCode={}", task.getTaskId(), task.getAgentCode(), e);
            taskService.markFailed(task.getTaskId(), AiAgentErrorCode.AGENT_INTERNAL_ERROR, "任务执行异常，请稍后重试", null);
        }
    }
}
