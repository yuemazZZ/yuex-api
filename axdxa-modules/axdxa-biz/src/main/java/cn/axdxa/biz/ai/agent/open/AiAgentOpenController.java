package cn.axdxa.biz.ai.agent.open;

import cn.axdxa.biz.ai.agent.domain.dto.AgentCallerContext;
import cn.axdxa.biz.ai.agent.domain.dto.AiAgentOpenRequest;
import cn.axdxa.biz.ai.agent.domain.dto.AiAgentOpenResponse;
import cn.axdxa.biz.ai.agent.domain.dto.AiAgentTaskOpenResponse;
import cn.axdxa.biz.ai.agent.domain.AiAgentTask;
import cn.axdxa.biz.ai.agent.service.AiAgentTaskService;
import cn.axdxa.common.core.service.ai.AiAgentErrorCode;
import cn.axdxa.common.core.service.ai.AiAgentInvokeException;
import cn.axdxa.common.core.service.ai.AiAgentInvokeResult;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.json.utils.JsonUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 智能体对外 HTTP 调用控制器（外部系统服务端到服务端调用）
 *
 * <p>本路径不经过 Sa-Token 登录拦截（已加入 security.excludes），由本控制器在入口处调用
 * {@link AgentOpenAuthService} 做 HMAC 签名认证、防重放、白名单、授权与限流。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/open/ai/agent")
public class AiAgentOpenController {

    /** 签名认证服务 */
    private final AgentOpenAuthService authService;

    /** 幂等与调用编排服务 */
    private final AgentOpenInvokeService openInvokeService;

    /** 外部异步任务服务 */
    private final AiAgentTaskService taskService;

    /**
     * 同步调用一个已发布、已启用的智能体
     *
     * @param agentCode 智能体编码
     * @param rawBody   原始请求体（用于签名摘要与 JSON 解析）
     * @param request   HTTP 请求
     * @return 成功 / 失败响应信封（HTTP 状态与错误码一致）
     */
    @PostMapping("/{agentCode}/invoke")
    public ResponseEntity<AiAgentOpenResponse> invoke(@PathVariable String agentCode,
                                                      @RequestBody(required = false) String rawBody,
                                                      HttpServletRequest request) {
        AgentCallerContext caller = null;
        boolean concurrencyAcquired = false;
        try {
            // 1. 认证：签名、时间窗、Nonce、IP、授权、QPS
            caller = authService.authenticate(request, rawBody, agentCode);
            // 2. 幂等键必填
            String requestId = request.getHeader(AgentOpenAuthService.HEADER_REQUEST_ID);
            requestId = requestId == null ? null : requestId.trim();
            if (requestId == null || !requestId.matches("^[A-Za-z0-9_-]{8,64}$")) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID,
                    "X-Request-Id 必填，长度 8~64，仅允许字母、数字、下划线、中划线");
            }
            // 3. 请求体解析
            AiAgentOpenRequest body;
            try {
                body = StringUtils.isBlank(rawBody) ? new AiAgentOpenRequest()
                    : JsonUtils.parseObject(rawBody, AiAgentOpenRequest.class);
                if (body == null) {
                    body = new AiAgentOpenRequest();
                }
            } catch (Exception e) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "请求体不是合法 JSON");
            }
            // 4. 并发闸门 + 幂等 + 运行时
            authService.acquireConcurrency(caller);
            concurrencyAcquired = true;
            AiAgentInvokeResult result = openInvokeService.invoke(caller, agentCode, body, requestId);
            return ResponseEntity.ok(AiAgentOpenResponse.success(result));
        } catch (AiAgentInvokeException e) {
            return ResponseEntity.status(toHttpStatus(e.getErrorCode()))
                .body(AiAgentOpenResponse.fail(e.getErrorCode().name(), e.getMessage(), e.getRunId()));
        } catch (Exception e) {
            log.error("AI 智能体开放接口异常，agentCode={}", agentCode, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(AiAgentOpenResponse.fail(AiAgentErrorCode.AGENT_INTERNAL_ERROR.name(), "服务内部错误", null));
        } finally {
            if (concurrencyAcquired) {
                authService.releaseConcurrency(caller);
            }
        }
    }

    /**
     * 流式调用一个已发布、已启用的智能体（SSE：事件 data 为 JSON，type 依次为 delta* → done / error）
     *
     * <p>鉴权、签名、防重放、授权、限流、幂等规则与同步接口一致。SSE 事件信封与同步接口不同：
     * delta 事件携带 {@code text} 增量，结束时 {@code done} 事件携带 {@code data}（最终结果：text / data / usage / durationMs），
     * 或 {@code error} 事件携带 {@code errorCode} 与 {@code message}。</p>
     *
     * @param agentCode 智能体编码
     * @param rawBody   原始请求体
     * @param request   HTTP 请求
     * @return SSE 流；认证 / 幂等 / 参数错误在建立流之前以普通 JSON 响应返回
     */
    @PostMapping(value = "/{agentCode}/invoke/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Object invokeStream(@PathVariable String agentCode,
                               @RequestBody(required = false) String rawBody,
                               HttpServletRequest request) {
        AgentCallerContext caller;
        String requestId;
        AiAgentOpenRequest body;
        try {
            // 1. 认证
            caller = authService.authenticate(request, rawBody, agentCode);
            // 2. 幂等键必填
            requestId = request.getHeader(AgentOpenAuthService.HEADER_REQUEST_ID);
            requestId = requestId == null ? null : requestId.trim();
            if (requestId == null || !requestId.matches("^[A-Za-z0-9_-]{8,64}$")) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID,
                    "X-Request-Id 必填，长度 8~64，仅允许字母、数字、下划线、中划线");
            }
            // 3. 请求体解析
            try {
                body = StringUtils.isBlank(rawBody) ? new AiAgentOpenRequest()
                    : JsonUtils.parseObject(rawBody, AiAgentOpenRequest.class);
                if (body == null) {
                    body = new AiAgentOpenRequest();
                }
            } catch (Exception e) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "请求体不是合法 JSON");
            }
            // 4. 并发闸门 + 幂等抢占（流式路径下锁的释放与结果写入在流结束后执行）
            authService.acquireConcurrency(caller);
        } catch (AiAgentInvokeException e) {
            return ResponseEntity.status(toHttpStatus(e.getErrorCode()))
                .body(AiAgentOpenResponse.fail(e.getErrorCode().name(), e.getMessage(), e.getRunId()));
        } catch (Exception e) {
            log.error("AI 智能体开放流式接口认证异常，agentCode={}", agentCode, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(AiAgentOpenResponse.fail(AiAgentErrorCode.AGENT_INTERNAL_ERROR.name(), "服务内部错误", null));
        }
        SseEmitter emitter = new SseEmitter(AgentOpenStreamSupport.STREAM_TIMEOUT_MS);
        final AgentCallerContext streamCaller = caller;
        // 并发许可与幂等锁在流真正结束（完成 / 失败 / 客户端断开）后释放，避免流式调用期间并发许可以及幂等状态提前释放
        AtomicBoolean settled = new AtomicBoolean(false);
        Runnable settle = () -> {
            if (settled.compareAndSet(false, true)) {
                authService.releaseConcurrency(streamCaller);
            }
        };
        try {
            openInvokeService.invokeStream(streamCaller, agentCode, body, requestId, emitter, settle);
        } catch (AiAgentInvokeException e) {
            settle.run();
            try {
                emitter.send(SseEmitter.event().name("message").data(Map.of(
                    "type", "error", "errorCode", e.getErrorCode().name(), "message", e.getMessage())));
            } catch (Exception ignored) {
                // 连接可能已关闭
            }
            emitter.complete();
        }
        return emitter;
    }

    /**
     * 错误码映射 HTTP 状态（与对外接入文档约定一致）
     *
     * @param code 错误码
     * @return HTTP 状态
     */
    private HttpStatus toHttpStatus(AiAgentErrorCode code) {
        if (code == null) {
            return HttpStatus.INTERNAL_SERVER_ERROR;
        }
        return switch (code) {
            case AGENT_INPUT_INVALID, MODEL_NOT_ALLOWED -> HttpStatus.BAD_REQUEST;
            case AUTH_INVALID -> HttpStatus.UNAUTHORIZED;
            case CALLER_FORBIDDEN -> HttpStatus.FORBIDDEN;
            case AGENT_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case AGENT_NOT_PUBLISHED, AGENT_DISABLED, AGENT_DUPLICATE_REQUEST -> HttpStatus.CONFLICT;
            case RATE_LIMITED -> HttpStatus.TOO_MANY_REQUESTS;
            case MODEL_UNAVAILABLE, AGENT_BUSY -> HttpStatus.SERVICE_UNAVAILABLE;
            case MODEL_CALL_FAILED, AGENT_OUTPUT_INVALID -> HttpStatus.BAD_GATEWAY;
            case MODEL_TIMEOUT -> HttpStatus.GATEWAY_TIMEOUT;
            case AGENT_INTERNAL_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
            case TASK_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case TASK_NOT_CANCELLABLE -> HttpStatus.CONFLICT;
        };
    }

    /**
     * 提交异步调用任务：立即返回 202 + 任务ID，由后台工作线程按队列执行
     *
     * @param agentCode 智能体编码
     * @param rawBody   原始请求体（与同步 /invoke 相同，另支持 sessionKey / endUser / userType）
     * @param request   HTTP 请求（必须带 X-Request-Id，用于持久幂等）
     * @return 202 + 任务视图（含 status=QUEUED）
     */
    @PostMapping("/{agentCode}/runs")
    public ResponseEntity<AiAgentTaskOpenResponse> submitRun(@PathVariable String agentCode,
                                                             @RequestBody(required = false) String rawBody,
                                                             HttpServletRequest request) {
        try {
            AgentCallerContext caller = authService.authenticate(request, rawBody, agentCode);
            String requestId = request.getHeader(AgentOpenAuthService.HEADER_REQUEST_ID);
            requestId = requestId == null ? null : requestId.trim();
            if (requestId == null || !requestId.matches("^[A-Za-z0-9_-]{8,64}$")) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID,
                    "X-Request-Id 必填，长度 8~64，仅允许字母、数字、下划线、中划线");
            }
            AiAgentOpenRequest body;
            try {
                body = StringUtils.isBlank(rawBody) ? new AiAgentOpenRequest()
                    : JsonUtils.parseObject(rawBody, AiAgentOpenRequest.class);
                if (body == null) {
                    body = new AiAgentOpenRequest();
                }
            } catch (Exception e) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "请求体不是合法 JSON");
            }
            AiAgentTask task = taskService.submit(caller, agentCode, body, requestId);
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(AiAgentTaskOpenResponse.success(taskService.view(task.getTaskId(), caller.getCallerId())));
        } catch (AiAgentInvokeException e) {
            return ResponseEntity.status(toHttpStatus(e.getErrorCode()))
                .body(AiAgentTaskOpenResponse.fail(e.getErrorCode().name(), e.getMessage()));
        } catch (Exception e) {
            log.error("AI 智能体异步任务提交异常，agentCode={}", agentCode, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(AiAgentTaskOpenResponse.fail(AiAgentErrorCode.AGENT_INTERNAL_ERROR.name(), "服务内部错误"));
        }
    }

    /**
     * 查询异步任务状态与结果（只能查本调用方自己的任务；结果保留到期后返回 TASK_NOT_FOUND）
     *
     * @param taskId  任务ID（提交接口返回的 runId）
     * @param request HTTP 请求（签名鉴权）
     * @return 任务视图（QUEUED / RUNNING / SUCCESS / FAILED / CANCELLED）
     */
    @GetMapping("/runs/{taskId}")
    public ResponseEntity<AiAgentTaskOpenResponse> getRun(@PathVariable Long taskId, HttpServletRequest request) {
        try {
            AgentCallerContext caller = authService.authenticateCaller(request, "");
            return ResponseEntity.ok(AiAgentTaskOpenResponse.success(taskService.view(taskId, caller.getCallerId())));
        } catch (AiAgentInvokeException e) {
            return ResponseEntity.status(toHttpStatus(e.getErrorCode()))
                .body(AiAgentTaskOpenResponse.fail(e.getErrorCode().name(), e.getMessage()));
        } catch (Exception e) {
            log.error("AI 智能体异步任务查询异常，taskId={}", taskId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(AiAgentTaskOpenResponse.fail(AiAgentErrorCode.AGENT_INTERNAL_ERROR.name(), "服务内部错误"));
        }
    }

    /**
     * 取消排队中的异步任务（已开始执行 / 已结束不可取消）
     *
     * @param taskId  任务ID
     * @param rawBody 原始请求体（通常为空，参与签名）
     * @param request HTTP 请求
     * @return 取消后的任务视图
     */
    @PostMapping("/runs/{taskId}/cancel")
    public ResponseEntity<AiAgentTaskOpenResponse> cancelRun(@PathVariable Long taskId,
                                                             @RequestBody(required = false) String rawBody,
                                                             HttpServletRequest request) {
        try {
            AgentCallerContext caller = authService.authenticateCaller(request, rawBody == null ? "" : rawBody);
            return ResponseEntity.ok(AiAgentTaskOpenResponse.success(taskService.cancel(taskId, caller.getCallerId())));
        } catch (AiAgentInvokeException e) {
            return ResponseEntity.status(toHttpStatus(e.getErrorCode()))
                .body(AiAgentTaskOpenResponse.fail(e.getErrorCode().name(), e.getMessage()));
        } catch (Exception e) {
            log.error("AI 智能体异步任务取消失败，taskId={}", taskId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(AiAgentTaskOpenResponse.fail(AiAgentErrorCode.AGENT_INTERNAL_ERROR.name(), "服务内部错误"));
        }
    }
}
