package cn.axdxa.biz.ai.agent.open;

import cn.axdxa.biz.ai.agent.domain.dto.AgentCallerContext;
import cn.axdxa.biz.ai.agent.domain.dto.AiAgentCallContext;
import cn.axdxa.biz.ai.agent.domain.dto.AiAgentOpenRequest;
import cn.axdxa.biz.ai.agent.enums.AiAgentCallerType;
import cn.axdxa.biz.ai.agent.service.IAiAgentRuntime;
import cn.axdxa.biz.ai.config.AiProperties;
import cn.axdxa.common.core.service.ai.AiAgentErrorCode;
import cn.axdxa.common.core.service.ai.AiAgentInvokeException;
import cn.axdxa.common.core.service.ai.AiAgentInvokeRequest;
import cn.axdxa.common.core.service.ai.AiAgentInvokeResult;
import cn.axdxa.common.core.service.ai.AiAgentStreamEvent;
import cn.axdxa.common.json.utils.JsonUtils;
import cn.axdxa.common.redis.utils.RedisUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 外部 HTTP 调用编排：幂等控制 + 调用运行时
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentOpenInvokeService {

    /** 智能体运行时 */
    private final IAiAgentRuntime runtime;

    /** AI 模块配置 */
    private final AiProperties aiProperties;

    /**
     * 执行一次外部调用（成功结果在幂等窗口内可重放）
     *
     * @param caller    已认证的调用方上下文
     * @param agentCode 智能体编码
     * @param body      请求体
     * @param requestId 幂等键（非空、已校验格式）
     * @return 调用结果
     */
    public AiAgentInvokeResult invoke(AgentCallerContext caller, String agentCode, AiAgentOpenRequest body, String requestId) {
        Duration ttl = Duration.ofHours(Math.max(1, aiProperties.getIdempotencyHours()));
        String lockKey = lockKey(caller.getCallerId(), requestId);
        String resultKey = resultKey(caller.getCallerId(), requestId);

        // 1. 先抢占幂等锁（SET NX EX）；已存在则尝试重放成功结果，否则视为执行中
        boolean acquired;
        try {
            acquired = RedisUtils.setObjectIfAbsent(lockKey, "1", ttl);
        } catch (Exception e) {
            log.warn("AI 智能体开放接口幂等组件不可用");
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "服务暂时不可用，请稍后重试");
        }
        if (!acquired) {
            AiAgentInvokeResult cached = readResult(resultKey);
            if (cached != null) {
                return cached;
            }
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_DUPLICATE_REQUEST, "同一 requestId 正在执行中，请稍后重试");
        }

        AiAgentInvokeRequest request = AiAgentInvokeRequest.builder()
            .agentCode(agentCode)
            .variables(body == null ? null : body.getVariables())
            .requestedModelCode(body == null ? null : body.getRequestedModelCode())
            .bizKey(body == null ? null : body.getBizKey())
            .sessionKey(body == null ? null : body.getSessionKey())
            .endUser(body == null ? null : body.getEndUser())
            .userType(body == null ? null : body.getUserType())
            .requestId(requestId)
            .callerName(caller.getCallerName())
            .build();
        AiAgentCallContext context = AiAgentCallContext.builder()
            .callerType(AiAgentCallerType.HTTP)
            .callerId(caller.getCallerId())
            .callerName(caller.getCallerName())
            .build();
        try {
            AiAgentInvokeResult result = runtime.invoke(request, context);
            // 2. 成功：在幂等窗口内保存结果快照（JSON 字符串，避免 Redisson 泛型反序列化成 Map）
            try {
                RedisUtils.setCacheObject(resultKey, JsonUtils.toJsonString(result), ttl);
            } catch (Exception e) {
                log.warn("AI 智能体开放接口保存幂等结果失败，runId={}", result.getRunId());
            }
            return result;
        } catch (RuntimeException e) {
            // 3. 失败：释放锁，允许调用方用同一 requestId 重试
            try {
                RedisUtils.deleteObject(lockKey);
            } catch (Exception ignored) {
                // 删除失败最多等到 TTL 到期，不影响本次错误返回
            }
            throw e;
        }
    }

    /**
     * 执行一次外部流式调用，把事件转发到 SSE，并在流终止后收尾幂等与并发
     *
     * <p>幂等规则：同一调用方 + requestId 正在进行中时拒绝（AGENT_DUPLICATE_REQUEST）；成功结果在幂等窗口内可重放
     * （以同步信封 data 返回 done 结果）；失败则释放锁，允许同一 requestId 重试。</p>
     *
     * @param caller    已认证的调用方上下文
     * @param agentCode 智能体编码
     * @param body      请求体
     * @param requestId 幂等键
     * @param emitter   SSE 连接
     * @param onSettled 流结束（完成 / 失败 / 断开）时回调，用于释放并发许可
     */
    public void invokeStream(AgentCallerContext caller, String agentCode, AiAgentOpenRequest body, String requestId,
                             SseEmitter emitter, Runnable onSettled) {
        Duration ttl = Duration.ofHours(Math.max(1, aiProperties.getIdempotencyHours()));
        String lockKey = lockKey(caller.getCallerId(), requestId);
        String resultKey = resultKey(caller.getCallerId(), requestId);

        // 1. 抢占幂等锁
        boolean acquired;
        try {
            acquired = RedisUtils.setObjectIfAbsent(lockKey, "1", ttl);
        } catch (Exception e) {
            log.warn("AI 智能体开放流式接口幂等组件不可用");
            onSettled.run();
            sendLifecycleError(emitter, AiAgentErrorCode.AGENT_INTERNAL_ERROR, "服务暂时不可用，请稍后重试", null);
            return;
        }
        if (!acquired) {
            AiAgentInvokeResult cached = readResult(resultKey);
            onSettled.run();
            if (cached != null) {
                sendLifecycleDone(emitter, cached);
            } else {
                sendLifecycleError(emitter, AiAgentErrorCode.AGENT_DUPLICATE_REQUEST, "同一 requestId 正在执行中，请稍后重试", null);
            }
            return;
        }

        AiAgentInvokeRequest request = AiAgentInvokeRequest.builder()
            .agentCode(agentCode)
            .variables(body == null ? null : body.getVariables())
            .requestedModelCode(body == null ? null : body.getRequestedModelCode())
            .bizKey(body == null ? null : body.getBizKey())
            .sessionKey(body == null ? null : body.getSessionKey())
            .endUser(body == null ? null : body.getEndUser())
            .userType(body == null ? null : body.getUserType())
            .requestId(requestId)
            .callerName(caller.getCallerName())
            .build();
        AiAgentCallContext context = AiAgentCallContext.builder()
            .callerType(AiAgentCallerType.HTTP)
            .callerId(caller.getCallerId())
            .callerName(caller.getCallerName())
            .build();
        AtomicBoolean terminalReached = new AtomicBoolean(false);
        AtomicBoolean closed = new AtomicBoolean(false);
        AtomicBoolean settled = new AtomicBoolean(false);
        Runnable settle = () -> {
            if (settled.compareAndSet(false, true)) {
                onSettled.run();
            }
        };

        Flow.Publisher<AiAgentStreamEvent> publisher = runtime.stream(request, context);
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
                if (event.isDone()) {
                    terminalReached.set(true);
                    // 才释放幂等锁并缓存成功结果
                    cacheResult(resultKey, event.getResult(), ttl);
                    emit(event.getType(), event, null);
                    completeAndSettle();
                } else if (event.isError()) {
                    terminalReached.set(true);
                    releaseLock(lockKey);
                    emit(event.getType(), event, null);
                    completeAndSettle();
                } else {
                    emit(event.getType(), event, null);
                }
            }

            @Override
            public void onError(Throwable t) {
                releaseLock(lockKey);
                completeAndSettle();
            }

            @Override
            public void onComplete() {
                // 发布者正常结束但未收到终止事件（例如取消）：保守释放锁，结果不可重放
                if (!terminalReached.get()) {
                    releaseLock(lockKey);
                }
                completeAndSettle();
            }

            /**
             * 完成 SSE 连接并释放并发许可
             */
            private void completeAndSettle() {
                if (closed.compareAndSet(false, true)) {
                    try {
                        emitter.complete();
                    } catch (Exception ignored) {
                        // 连接可能已关闭
                    }
                }
                settle.run();
            }

            /**
             * 向 SSE 连接发送一个事件
             *
             * @param type  事件类型
             * @param event 事件
             * @param data  覆盖 data（null 表示使用事件本体）
             */
            private void emit(String type, AiAgentStreamEvent event, Map<String, Object> data) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("type", type);
                if (event.getText() != null) {
                    payload.put("text", event.getText());
                }
                if (event.getResult() != null) {
                    payload.put("data", event.getResult());
                }
                if (event.getErrorCode() != null) {
                    payload.put("errorCode", event.getErrorCode());
                    payload.put("message", event.getMessage());
                    payload.put("runId", event.getRunId());
                }
                sendSse(emitter, payload, e -> {
                    // 客户端断开：取消订阅，让运行时中止模型调用并记录失败
                    closed.set(true);
                    if (subscription != null) {
                        subscription.cancel();
                    }
                    releaseLock(lockKey);
                    settle.run();
                });
            }
        });
        emitter.onCompletion(() -> {
            if (!terminalReached.get()) {
                releaseLock(lockKey);
            }
            settle.run();
        });
        emitter.onTimeout(() -> {
            releaseLock(lockKey);
            try {
                emitter.complete();
            } catch (Exception ignored) {
                // 连接可能已关闭
            }
            settle.run();
        });
    }

    /**
     * SSE 发送辅助：发送失败时触发回调
     *
     * @param emitter  SSE 连接
     * @param payload  事件数据
     * @param onFailed 发送失败回调
     */
    private void sendSse(SseEmitter emitter, Map<String, Object> payload, java.util.function.Consumer<Exception> onFailed) {
        try {
            emitter.send(SseEmitter.event().name("message").data(payload, MediaType.APPLICATION_JSON));
        } catch (Exception e) {
            onFailed.accept(e);
        }
    }

    /**
     * 发送生命周期错误事件并完成连接
     *
     * @param emitter   SSE 连接
     * @param errorCode 错误码
     * @param message   错误信息
     * @param runId     运行记录ID
     */
    private void sendLifecycleError(SseEmitter emitter, AiAgentErrorCode errorCode, String message, String runId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "error");
        payload.put("errorCode", errorCode.name());
        payload.put("message", message);
        payload.put("runId", runId);
        sendSse(emitter, payload, e -> { });
        try {
            emitter.complete();
        } catch (Exception ignored) {
            // 连接可能已关闭
        }
    }

    /**
     * 发送生命周期 done 事件并完成连接
     *
     * @param emitter SSE 连接
     * @param result  重放的最终结果
     */
    private void sendLifecycleDone(SseEmitter emitter, AiAgentInvokeResult result) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "done");
        payload.put("data", result);
        sendSse(emitter, payload, e -> { });
        try {
            emitter.complete();
        } catch (Exception ignored) {
            // 连接可能已关闭
        }
    }

    /**
     * 缓存成功结果（失败只 warn）
     *
     * @param resultKey Redis key
     * @param result    结果
     * @param ttl       过期时间
     */
    private void cacheResult(String resultKey, AiAgentInvokeResult result, Duration ttl) {
        try {
            RedisUtils.setCacheObject(resultKey, JsonUtils.toJsonString(result), ttl);
        } catch (Exception e) {
            log.warn("AI 智能体开放流式接口保存幂等结果失败，runId={}", result == null ? null : result.getRunId());
        }
    }

    /**
     * 释放幂等锁（失败只 warn）
     *
     * @param lockKey Redis key
     */
    private void releaseLock(String lockKey) {
        try {
            RedisUtils.deleteObject(lockKey);
        } catch (Exception ignored) {
            // 删除失败最迟到 TTL 到期
        }
    }

    /**
     * 读取幂等结果
     *
     * @param resultKey Redis key
     * @return 结果；不存在或解析失败返回 null
     */
    private AiAgentInvokeResult readResult(String resultKey) {
        try {
            Object value = RedisUtils.getCacheObject(resultKey);
            if (value == null) {
                return null;
            }
            return JsonUtils.parseObject(String.valueOf(value), AiAgentInvokeResult.class);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 幂等锁 key
     *
     * @param callerId  调用方ID
     * @param requestId 请求ID
     * @return key
     */
    public static String lockKey(Long callerId, String requestId) {
        return "ai:agent:idem:lock:" + callerId + ":" + requestId;
    }

    /**
     * 幂等结果 key
     *
     * @param callerId  调用方ID
     * @param requestId 请求ID
     * @return key
     */
    public static String resultKey(Long callerId, String requestId) {
        return "ai:agent:idem:result:" + callerId + ":" + requestId;
    }
}
