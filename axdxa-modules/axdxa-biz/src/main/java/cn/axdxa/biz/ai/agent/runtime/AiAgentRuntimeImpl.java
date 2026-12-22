package cn.axdxa.biz.ai.agent.runtime;

import cn.axdxa.biz.ai.agent.domain.AiAgent;
import cn.axdxa.biz.ai.agent.domain.AiAgentRun;
import cn.axdxa.biz.ai.agent.domain.AiAgentVersion;
import cn.axdxa.biz.ai.agent.domain.dto.AgentConfigDTO;
import cn.axdxa.biz.ai.agent.domain.dto.AiAgentCallContext;
import cn.axdxa.biz.ai.agent.enums.AiAgentCallerType;
import cn.axdxa.biz.ai.agent.enums.AiAgentOutputFormat;
import cn.axdxa.biz.ai.agent.enums.AiAgentRunStatus;
import cn.axdxa.biz.ai.agent.mapper.AiAgentMapper;
import cn.axdxa.biz.ai.agent.mapper.AiAgentRunMapper;
import cn.axdxa.biz.ai.agent.mapper.AiAgentVersionMapper;
import cn.axdxa.biz.ai.agent.memory.AiAgentMemoryToolFactory;
import cn.axdxa.biz.ai.agent.async.AiAgentStreamExecutor;
import cn.axdxa.biz.ai.agent.service.IAiAgentRuntime;
import cn.axdxa.biz.ai.agent.session.AgentSessionManager;
import cn.axdxa.biz.ai.agent.support.AgentConfigCodec;
import cn.axdxa.biz.ai.agent.support.AgentPromptRenderer;
import cn.axdxa.biz.ai.config.AiProperties;
import cn.axdxa.biz.ai.domain.dto.AiResolvedModel;
import cn.axdxa.biz.ai.enums.AiSceneCode;
import cn.axdxa.biz.ai.enums.AiStatus;
import cn.axdxa.biz.ai.gateway.AiChatCommand;
import cn.axdxa.biz.ai.gateway.AiChatResult;
import cn.axdxa.biz.ai.gateway.IAiChatGateway;
import cn.axdxa.biz.ai.service.IAiModelResolver;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.service.ai.AiAgentErrorCode;
import cn.axdxa.common.core.service.ai.AiAgentInvokeException;
import cn.axdxa.common.core.service.ai.AiAgentInvokeRequest;
import cn.axdxa.common.core.service.ai.AiAgentInvokeResult;
import cn.axdxa.common.core.service.ai.AiAgentInvoker;
import cn.axdxa.common.core.service.ai.AiAgentStreamEvent;
import cn.axdxa.common.core.service.ai.AiAgentUsage;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.json.utils.JsonUtils;
import cn.axdxa.common.satoken.utils.LoginHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.ai.tool.ToolCallback;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Flow;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/**
 * AI 智能体运行时实现（同时实现 common-core 的 AiAgentInvoker 契约）
 *
 * <p>统一承载三种调用来源：后端服务（SERVICE）、外部 HTTP（HTTP）、管理端调试（ADMIN_DEBUG）。
 * 每次调用只读版本快照；模型不可用不降级；JSON 输出必须通过服务端 Schema 校验；
 * 运行记录先写 RUNNING 再独立更新，记录失败不影响主调用结果。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class AiAgentRuntimeImpl implements IAiAgentRuntime, AiAgentInvoker {

    /** 智能体 Mapper */
    private final AiAgentMapper agentMapper;

    /** 版本 Mapper */
    private final AiAgentVersionMapper versionMapper;

    /** 运行记录 Mapper */
    private final AiAgentRunMapper runMapper;

    /** 统一模型解析器 */
    private final IAiModelResolver modelResolver;

    /** 模型调用网关 */
    private final IAiChatGateway chatGateway;

    /** AI 模块配置 */
    private final AiProperties aiProperties;

    /** 会话记忆管理（Spring AI 2.1 Session API） */
    private final AgentSessionManager sessionManager;

    /** 长期记忆工具工厂 */
    private final AiAgentMemoryToolFactory memoryToolFactory;

    /** 流式执行专用有界线程池（替代每流一个裸线程） */
    private final AiAgentStreamExecutor streamExecutor;

    /**
     * 后端服务调用（调用来源 SERVICE，读取已发布版本）
     *
     * @param request 调用请求
     * @return 调用结果
     */
    @Override
    public AiAgentInvokeResult invoke(AiAgentInvokeRequest request) {
        String callerName = request == null ? null : request.getCallerName();
        return invoke(request, AiAgentCallContext.service(callerName));
    }

    /**
     * 带调用来源上下文调用
     *
     * @param request 调用请求
     * @param context 调用来源上下文
     * @return 调用结果
     */
    @Override
    public AiAgentInvokeResult invoke(AiAgentInvokeRequest request, AiAgentCallContext context) {
        if (request == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "调用请求不能为空");
        }
        String agentCode = StringUtils.trimToNull(request.getAgentCode());
        if (agentCode == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "agentCode 不能为空");
        }
        AiAgent agent = agentMapper.selectOne(Wrappers.<AiAgent>lambdaQuery().eq(AiAgent::getAgentCode, agentCode));
        if (agent == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_NOT_FOUND, "智能体不存在：" + agentCode);
        }
        if (agent.getPublishedVersionId() == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_NOT_PUBLISHED, "智能体尚未发布：" + agentCode);
        }
        if (!AiStatus.ENABLED.getCode().equals(agent.getStatus())) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_DISABLED, "智能体已停用：" + agentCode);
        }
        AiAgentVersion version = versionMapper.selectById(agent.getPublishedVersionId());
        if (version == null || version.getPublishTime() == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_NOT_PUBLISHED, "智能体没有可用的已发布版本");
        }
        AiAgentCallContext effective = context == null ? AiAgentCallContext.service(request.getCallerName()) : context;
        return execute(agent, version, request, effective);
    }

    /**
     * 管理端调试当前草稿（不改变发布指针，允许未发布 / 已停用）
     *
     * @param agentId            智能体ID
     * @param variables          提示词变量
     * @param requestedModelCode 可选：显式指定模型编码
     * @return 调用结果
     */
    @Override
    public AiAgentInvokeResult debugDraft(Long agentId, Map<String, Object> variables, String requestedModelCode, String sessionKey) {
        DraftTarget target = resolveDraft(agentId);
        AiAgent agent = target.agent();
        AiAgentVersion draft = target.version();
        AiAgentInvokeRequest request = AiAgentInvokeRequest.builder()
            .agentCode(agent.getAgentCode())
            .variables(variables)
            .requestedModelCode(requestedModelCode)
            .sessionKey(sessionKey)
            .callerName("admin-debug")
            .build();
        return execute(agent, draft, request, debugContext());
    }

    /**
     * 后端服务流式调用（便捷方法，调用来源 SERVICE）
     *
     * @param request 调用请求
     * @return 最终完整结果
     */
    @Override
    public AiAgentInvokeResult invokeStream(AiAgentInvokeRequest request, Consumer<String> listener) {
        String callerName = request == null ? null : request.getCallerName();
        return executeStream(request, AiAgentCallContext.service(callerName), listener);
    }

    /**
     * 后端服务事件流调用（每个订阅独立执行一次模型调用）
     *
     * @param request 调用请求
     * @return 事件流发布者
     */
    @Override
    public Flow.Publisher<AiAgentStreamEvent> stream(AiAgentInvokeRequest request) {
        String callerName = request == null ? null : request.getCallerName();
        return subscriber -> runStreamDaemon(request, AiAgentCallContext.service(callerName),
            event -> pushTo(subscriber, event));
    }

    /**
     * 带调用来源上下文的流式调用（外部 HTTP SSE 使用）
     *
     * @param request 调用请求
     * @param context 调用来源上下文
     * @return 事件流发布者
     */
    @Override
    public Flow.Publisher<AiAgentStreamEvent> stream(AiAgentInvokeRequest request, AiAgentCallContext context) {
        AiAgentCallContext effective = context == null ? AiAgentCallContext.service(request == null ? null : request.getCallerName()) : context;
        return subscriber -> runStreamDaemon(request, effective, event -> pushTo(subscriber, event));
    }

    /**
     * 管理端调试草稿的流式事件发布者（每个订阅独立执行一次；不需要登录态线程变量）
     *
     * @param agentId            智能体ID
     * @param variables          提示词变量
     * @param requestedModelCode 可选：显式指定模型编码
     * @return 事件流发布者
     */
    @Override
    public Flow.Publisher<AiAgentStreamEvent> debugDraftStream(Long agentId, Map<String, Object> variables, String requestedModelCode, String sessionKey) {
        // 必须在 Web 请求线程先取登录管理员身份（worker 线程没有 Sa-Token 上下文）
        AiAgentCallContext debugContext = debugContext();
        return subscriber -> runStreamDaemon(null, null, event -> pushTo(subscriber, event), target -> {
            DraftTarget draft = resolveDraft(agentId);
            AiAgentInvokeRequest request = AiAgentInvokeRequest.builder()
                .agentCode(draft.agent().getAgentCode())
                .variables(variables)
                .requestedModelCode(requestedModelCode)
                .sessionKey(sessionKey)
                .callerName("admin-debug")
                .build();
            return new ResolvedDraft(draft.agent(), draft.version(), request, debugContext);
        });
    }

    /**
     * 解析草稿调试目标（智能体 + 当前草稿版本）
     *
     * @param agentId 智能体ID
     * @return 调试目标
     */
    private DraftTarget resolveDraft(Long agentId) {
        AiAgent agent = agentId == null ? null : agentMapper.selectById(agentId);
        if (agent == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_NOT_FOUND, "智能体不存在或已删除");
        }
        AiAgentVersion draft = agent.getDraftVersionId() == null ? null : versionMapper.selectById(agent.getDraftVersionId());
        if (draft == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_NOT_PUBLISHED, "智能体没有可调试的草稿");
        }
        return new DraftTarget(agent, draft);
    }

    /**
     * 构造管理端调试上下文
     *
     * @return 调用来源上下文
     */
    private AiAgentCallContext debugContext() {
        Long userId = LoginHelper.getUserId();
        return AiAgentCallContext.builder()
            .callerType(AiAgentCallerType.ADMIN_DEBUG)
            .callerName(userId == null ? null : String.valueOf(userId))
            .createBy(userId)
            .build();
    }

    /**
     * 解析已发布目标并校验可用性
     *
     * @param request 调用请求
     * @param context 调用来源上下文
     * @return 解析后的调用目标
     */
    private ResolvedDraft resolvePublished(AiAgentInvokeRequest request, AiAgentCallContext context) {
        if (request == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "调用请求不能为空");
        }
        String agentCode = StringUtils.trimToNull(request.getAgentCode());
        if (agentCode == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "agentCode 不能为空");
        }
        AiAgent agent = agentMapper.selectOne(Wrappers.<AiAgent>lambdaQuery().eq(AiAgent::getAgentCode, agentCode));
        if (agent == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_NOT_FOUND, "智能体不存在：" + agentCode);
        }
        if (agent.getPublishedVersionId() == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_NOT_PUBLISHED, "智能体尚未发布：" + agentCode);
        }
        if (!AiStatus.ENABLED.getCode().equals(agent.getStatus())) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_DISABLED, "智能体已停用：" + agentCode);
        }
        AiAgentVersion version = versionMapper.selectById(agent.getPublishedVersionId());
        if (version == null || version.getPublishTime() == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_NOT_PUBLISHED, "智能体没有可用的已发布版本");
        }
        AiAgentCallContext effective = context == null ? AiAgentCallContext.service(request.getCallerName()) : context;
        return new ResolvedDraft(agent, version, request, effective);
    }

    /**
     * 草稿调试目标（智能体 + 版本）
     *
     * @param agent   智能体
     * @param version 版本
     */
    private record DraftTarget(AiAgent agent, AiAgentVersion version) {
    }

    /**
     * 已解析的调用目标（智能体 + 版本 + 请求 + 来源）
     *
     * @param agent   智能体
     * @param version 版本
     * @param request 请求
     * @param context 调用来源
     */
    private record ResolvedDraft(AiAgent agent, AiAgentVersion version, AiAgentInvokeRequest request, AiAgentCallContext context) {
    }

    /**
     * 调用前置校验结果（渲染后的变量、模型、输出格式、提示词）
     *
     * @param config          智能体配置
     * @param userPrompt      渲染后的用户消息
     * @param resolved        实际使用的模型
     * @param jsonMode        是否 JSON 输出
     * @param schemaNode      JSON Schema（仅 JSON 模式）
     * @param systemPrompt    追加了输出约束的系统提示词
     */
    private record Prepared(AgentConfigDTO config, String userPrompt, AiResolvedModel resolved,
                            boolean jsonMode, JsonNode schemaNode, String systemPrompt) {
    }

    /**
     * 执行调用前的通用准备：渲染变量、写运行记录、解析模型、输出格式
     *
     * @param agent   智能体
     * @param version 版本
     * @param request 请求
     * @param context 来源
     * @param start   开始时间
     * @return 准备结果（含运行记录）
     */
    private PreparedExecution prepare(AiAgent agent, AiAgentVersion version, AiAgentInvokeRequest request,
                                      AiAgentCallContext context, Date start) {
        AgentConfigDTO config;
        try {
            config = AgentConfigCodec.fromJson(version.getConfigJson());
        } catch (Exception e) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "智能体配置损坏，请联系管理员");
        }
        if (config == null || config.getModel() == null || config.getOutput() == null || config.getInputVariables() == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "智能体配置不完整，请联系管理员");
        }
        // 1. 渲染用户消息（变量校验不通过时不产生模型调用，也不写运行记录）
        String userPrompt = AgentPromptRenderer.renderUserPrompt(config, request.getVariables());
        // 1.1 会话记忆（若开启）：校验 endUser / sessionKey、加会话串行锁并加载活动视图历史
        AgentSessionManager.PreparedSession session = sessionManager.prepare(agent, version, config, context, request);
        // 2. 先写 RUNNING 运行记录（独立事务；失败不影响主流程）
        AiAgentRun run = beginRun(agent, version, request, context, start, userPrompt);
        try {
            // 3. 解析模型：显式指定必须在允许列表内；解析失败明确报错，不降级
            String requested = StringUtils.trimToNull(request.getRequestedModelCode());
            String defaultModelCode = config.getModel().getDefaultModelCode();
            List<String> allowed = config.getModel().getAllowedModelCodes();
            if (requested != null && (allowed == null || !allowed.contains(requested))) {
                throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_NOT_ALLOWED, "模型[" + requested + "]不在该智能体允许的模型范围内");
            }
            AiResolvedModel resolved;
            try {
                resolved = modelResolver.resolve(AiSceneCode.AGENT.getCode(), requested, defaultModelCode);
            } catch (ServiceException e) {
                throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_UNAVAILABLE, e.getMessage());
            }
            if (config.getModel().getMaxTokens() != null && resolved.getMaxOutputTokens() != null
                && config.getModel().getMaxTokens() > resolved.getMaxOutputTokens()) {
                throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_UNAVAILABLE, "智能体最大输出 token 超过模型硬上限");
            }
            // 4. 输出格式与 Schema
            AiAgentOutputFormat format = AiAgentOutputFormat.ofCode(config.getOutput().getFormat());
            if (format == null) {
                format = AiAgentOutputFormat.TEXT;
            }
            boolean jsonMode = format == AiAgentOutputFormat.JSON;
            JsonNode schemaNode = null;
            String systemPrompt = config.getSystemPrompt();
            if (jsonMode) {
                try {
                    schemaNode = JsonUtils.getObjectMapper().readTree(config.getOutput().getSchema());
                } catch (Exception e) {
                    throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "智能体的 JSON Schema 配置损坏");
                }
                systemPrompt = systemPrompt + "\n\n输出要求：只输出一个 JSON 对象，不要输出 markdown 代码块或任何解释文字。"
                    + "必须严格符合以下 JSON Schema：\n" + config.getOutput().getSchema();
            }
            // 5. 长期记忆（若开启）：自动注入 memory_* 工具与索引到系统提示词（scope 与会话一致但不含 sessionKey）
            List<ToolCallback> tools = List.of();
            if (config.getMemory() != null && Boolean.TRUE.equals(config.getMemory().getEnabled())) {
                AgentSessionManager.AgentScope scope = sessionManager.resolveScope(agent, context, request);
                AiAgentMemoryToolFactory.MemoryToolContext memoryCtx = memoryToolFactory.context(
                    scope, agent, run == null ? null : run.getRunId(), config.getMemory());
                tools = memoryToolFactory.create(memoryCtx);
                String index = memoryToolFactory.renderIndex(memoryCtx);
                StringBuilder extra = new StringBuilder();
                extra.append("\n\n长期记忆：你可以使用 memory_* 工具读取、检索和维护当前用户的长期记忆。长期记忆可能已过时，使用前请结合当前对话核实；")
                    .append("不要记录临时任务细节、可从代码或仓库推导的内容。");
                if (!index.isEmpty()) {
                    extra.append("\n当前长期记忆索引（key 与描述；详情用 memory_view 查看）：\n").append(index);
                }
                systemPrompt = systemPrompt + extra;
            }
            return new PreparedExecution(config, userPrompt, resolved, jsonMode, schemaNode, systemPrompt, run, session, tools);
        } catch (AiAgentInvokeException e) {
            e.setRunId(run == null ? null : String.valueOf(run.getRunId()));
            finishRunFailed(run, e.getErrorCode(), e.getMessage(), System.currentTimeMillis() - start.getTime());
            sessionManager.release(session);
            throw e;
        } catch (RuntimeException e) {
            sessionManager.release(session);
            throw e;
        }
    }

    /**
     * 执行前的准备结果（含已写入的 RUNNING 运行记录）
     *
     * @param config       智能体配置
     * @param userPrompt   渲染后的用户消息
     * @param resolved     实际模型
     * @param jsonMode     是否 JSON 输出
     * @param schemaNode   JSON Schema
     * @param systemPrompt 系统提示词
     * @param run          运行记录
     * @param session      会话记忆上下文（未开启会话为 null）
     * @param tools        本次可用的工具回调（长期记忆工具等）
     */
    private record PreparedExecution(AgentConfigDTO config, String userPrompt, AiResolvedModel resolved,
                                     boolean jsonMode, JsonNode schemaNode, String systemPrompt, AiAgentRun run,
                                     AgentSessionManager.PreparedSession session, List<ToolCallback> tools) {
    }

    /**
     * 同步等待流式调用完成（后端服务 invokeStream 使用）
     *
     * @param request  调用请求
     * @param context  调用来源
     * @param listener 增量文本回调
     * @return 最终结果
     */
    private AiAgentInvokeResult executeStream(AiAgentInvokeRequest request, AiAgentCallContext context, Consumer<String> listener) {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        Object[] resultHolder = new Object[1];
        AiAgentInvokeException[] errorHolder = new AiAgentInvokeException[1];
        CountDownLatch latch = new CountDownLatch(1);
        Consumer<String> effective = listener == null ? null : listener;
        runStreamInternal(resolvePublished(request, context), effective, cancelled::get, event -> {
            if (event.isDone()) {
                resultHolder[0] = event.getResult();
            } else if (event.isError()) {
                errorHolder[0] = new AiAgentInvokeException(AiAgentErrorCode.valueOf(event.getErrorCode()), event.getMessage());
                errorHolder[0].setRunId(event.getRunId());
            }
        }, latch::countDown);
        try {
            latch.await(Math.max(1, aiProperties.getChatTimeoutSeconds()) + 5L, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "等待流式输出被中断");
        }
        if (errorHolder[0] != null) {
            throw errorHolder[0];
        }
        if (resultHolder[0] == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_TIMEOUT, "等待流式输出超时");
        }
        return (AiAgentInvokeResult) resultHolder[0];
    }

    /**
     * 在独立线程执行流式调用，并把事件推送给订阅者或回调
     *
     * @param request  调用请求（发布目标；调试时可空）
     * @param context  调用来源（调试时可空）
     * @param emitter  事件推送回调
     */
    private void runStreamDaemon(AiAgentInvokeRequest request, AiAgentCallContext context,
                                 Consumer<AiAgentStreamEvent> emitter) {
        runStreamDaemon(request, context, emitter, null);
    }

    /**
     * 在独立线程执行流式调用（可自定义目标解析，供草稿调试使用）
     *
     * @param request  调用请求（发布目标；调试时为空）
     * @param context  调用来源
     * @param emitter  事件推送回调
     * @param targetResolver 目标解析器（可空；空则按已发布目标解析）
     */
    private void runStreamDaemon(AiAgentInvokeRequest request, AiAgentCallContext context,
                                 Consumer<AiAgentStreamEvent> emitter, Function<AiAgentInvokeRequest, ResolvedDraft> targetResolver) {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        Runnable worker = () -> {
            try {
                ResolvedDraft target = targetResolver == null ? resolvePublished(request, context) : targetResolver.apply(request);
                runStreamInternal(target, null, cancelled::get, emitter, null);
            } catch (AiAgentInvokeException e) {
                emitter.accept(AiAgentStreamEvent.error(e.getErrorCode(), e.getMessage(), e.getRunId()));
            } catch (Exception e) {
                log.error("智能体流式执行异常", e);
                emitter.accept(AiAgentStreamEvent.error(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "智能体执行异常，请联系管理员", null));
            }
        };
        if (!streamExecutor.submit(worker)) {
            // 有界线程池已满：立即给订阅者回错误事件，不排队无限堆积
            emitter.accept(AiAgentStreamEvent.error(AiAgentErrorCode.AGENT_BUSY, "流式执行队列已满，请稍后重试", null));
        }
    }

    /**
     * 推送事件给 Flow 订阅者（推送失败只记录日志，不中断上游记录流程）
     *
     * @param subscriber 订阅者
     * @param event      事件
     */
    private void pushTo(Flow.Subscriber<? super AiAgentStreamEvent> subscriber, AiAgentStreamEvent event) {
        try {
            subscriber.onNext(event);
        } catch (Exception e) {
            log.debug("智能体流式事件推送失败（订阅者可能已关闭）");
        }
    }

    /**
     * 流式执行核心（同步阻塞直到终止；由独立线程调用，避免阻塞 Web 请求线程）
     *
     * @param target      调用目标
     * @param listener    增量文本回调（可空）
     * @param cancelled   是否已被取消（可空表示未取消失败判断由 event 回调决定）
     * @param eventEmitter 事件回调（可空；null 表示仅使用 listener）
     * @param onFinished  结束通知（可空）
     */
    private void runStreamInternal(ResolvedDraft target, Consumer<String> listener, BooleanSupplier cancelled,
                                   Consumer<AiAgentStreamEvent> eventEmitter, Runnable onFinished) {
        AiAgent agent = target.agent();
        AiAgentVersion version = target.version();
        AiAgentInvokeRequest request = target.request();
        AiAgentCallContext context = target.context();
        Date start = new Date();
        PreparedExecution prepared;
        try {
            prepared = prepare(agent, version, request, context, start);
        } catch (AiAgentInvokeException e) {
            if (eventEmitter != null) {
                eventEmitter.accept(AiAgentStreamEvent.error(e.getErrorCode(), e.getMessage(), e.getRunId()));
            }
            if (onFinished != null) {
                onFinished.run();
            }
            if (listener == null && eventEmitter == null) {
                throw e;
            }
            return;
        }
        AiAgentRun run = prepared.run();
        String runId = run == null ? null : String.valueOf(run.getRunId());
        AgentConfigDTO config = prepared.config();
        AiResolvedModel resolved = prepared.resolved();
        int maxAttempts = prepared.jsonMode() ? 2 : 1;
        AiChatResult lastResult = null;
        String outputText = null;
        Map<String, Object> data = null;
        String lastProblem = null;
        Integer promptTokens = null;
        Integer completionTokens = null;
        Integer totalTokens = null;
        try {
            for (int attempt = 0; attempt < maxAttempts; attempt++) {
                String attemptPrompt = prepared.userPrompt();
                if (attempt > 0) {
                    attemptPrompt = attemptPrompt + "\n\n上一次输出不合法：" + lastProblem
                        + "。请重新只输出一个符合上述 JSON Schema 的 JSON 对象，不要输出任何其他文字。";
                }
                StringBuilder attemptText = new StringBuilder();
                AiChatResult chatResult;
                try {
                    chatResult = chatGateway.streamChat(AiChatCommand.builder()
                        .model(resolved)
                        .systemPrompt(prepared.systemPrompt())
                        .userPrompt(attemptPrompt)
                        .temperature(config.getModel().getTemperature())
                        .topP(config.getModel().getTopP())
                        .maxTokens(config.getModel().getMaxTokens())
                        .jsonObject(prepared.jsonMode())
                        .history(prepared.session() == null ? null : prepared.session().history())
                        .toolCallbacks(prepared.tools())
                        .build(), delta -> {
                            if (cancelled != null && cancelled.getAsBoolean()) {
                                throw new IllegalStateException("client cancelled");
                            }
                            attemptText.append(delta);
                            if (eventEmitter != null) {
                                eventEmitter.accept(AiAgentStreamEvent.delta(delta));
                            } else if (listener != null) {
                                listener.accept(delta);
                            }
                        });
                } catch (AiAgentInvokeException e) {
                    throw e;
                } catch (Exception e) {
                    if (cancelled != null && cancelled.getAsBoolean()) {
                        throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_CALL_FAILED, "客户端已取消");
                    }
                    log.warn("智能体流式调用模型异常，agentCode={}", agent.getAgentCode(), e);
                    throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_CALL_FAILED, "模型调用失败，请稍后重试");
                }
                lastResult = chatResult;
                promptTokens = addTokens(promptTokens, chatResult.getPromptTokens());
                completionTokens = addTokens(completionTokens, chatResult.getCompletionTokens());
                totalTokens = addTokens(totalTokens, chatResult.getTotalTokens());
                outputText = chatResult.getText();
                if (!prepared.jsonMode()) {
                    break;
                }
                JsonNode parsed = AgentOutputParser.parseObject(outputText);
                if (parsed == null) {
                    lastProblem = "输出不是合法 JSON 对象";
                } else {
                    List<String> errors = AgentJsonSchemaValidator.validate(prepared.schemaNode(), parsed);
                    if (errors.isEmpty()) {
                        data = AgentOutputParser.toMap(parsed);
                        break;
                    }
                    lastProblem = "输出不符合 JSON Schema：" + String.join("；", errors.subList(0, Math.min(3, errors.size())));
                }
                if (attempt == maxAttempts - 1) {
                    throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_OUTPUT_INVALID, lastProblem);
                }
                // 修复重试会重新生成完整文本：先告诉流式消费方本次 attempt 作废（通过 done.data 仅给最终结果）
            }
            long durationMs = System.currentTimeMillis() - start.getTime();
            AiAgentUsage usage = (promptTokens != null || completionTokens != null || totalTokens != null)
                ? AiAgentUsage.builder().promptTokens(promptTokens).completionTokens(completionTokens).totalTokens(totalTokens).build() : null;
            // 会话记忆：流式完成后写入本轮 user / assistant 事件，并按版本配置执行上下文压缩
            if (prepared.session() != null) {
                sessionManager.appendTurn(prepared.session(), prepared.userPrompt(), outputText,
                    StringUtils.isNotBlank(request.getRequestId()) ? request.getRequestId() : runId);
                sessionManager.compactIfNeeded(prepared.session(), config, resolved);
            }
            finishRunSuccess(run, resolved, config, lastResult, outputText, promptTokens, completionTokens, totalTokens, durationMs);
            AiAgentInvokeResult result = AiAgentInvokeResult.builder()
                .runId(runId)
                .agentCode(agent.getAgentCode())
                .versionNo(version.getVersionNo())
                .text(outputText)
                .data(data)
                .modelCode(resolved.getModelCode())
                .usage(usage)
                .finishReason(lastResult == null ? null : lastResult.getFinishReason())
                .durationMs(durationMs)
                .build();
            if (eventEmitter != null) {
                eventEmitter.accept(AiAgentStreamEvent.done(result));
            }
        } catch (AiAgentInvokeException e) {
            e.setRunId(runId);
            finishRunFailed(run, e.getErrorCode(), e.getMessage(), System.currentTimeMillis() - start.getTime());
            if (eventEmitter != null) {
                eventEmitter.accept(AiAgentStreamEvent.error(e.getErrorCode(), e.getMessage(), runId));
            } else {
                throw e;
            }
        } catch (Exception e) {
            log.error("智能体流式执行异常，agentCode={}, runId={}", agent.getAgentCode(), runId, e);
            AiAgentInvokeException wrapped = new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "智能体执行异常，请联系管理员");
            wrapped.setRunId(runId);
            finishRunFailed(run, AiAgentErrorCode.AGENT_INTERNAL_ERROR, wrapped.getMessage(), System.currentTimeMillis() - start.getTime());
            if (eventEmitter != null) {
                eventEmitter.accept(AiAgentStreamEvent.error(AiAgentErrorCode.AGENT_INTERNAL_ERROR, wrapped.getMessage(), runId));
            } else {
                throw wrapped;
            }
        } finally {
            sessionManager.release(prepared.session());
            if (onFinished != null) {
                onFinished.run();
            }
        }
    }

    /**
     * 执行一次智能体调用（两类入口共用）
     *
     * @param agent   智能体
     * @param version 版本快照（已发布版本或调试草稿）
     * @param request 调用请求
     * @param context 调用来源上下文
     * @return 调用结果
     */
    private AiAgentInvokeResult execute(AiAgent agent, AiAgentVersion version, AiAgentInvokeRequest request,
                                         AiAgentCallContext context) {
        AgentConfigDTO config;
        try {
            config = AgentConfigCodec.fromJson(version.getConfigJson());
        } catch (Exception e) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "智能体配置损坏，请联系管理员");
        }
        if (config == null || config.getModel() == null || config.getOutput() == null || config.getInputVariables() == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "智能体配置不完整，请联系管理员");
        }
        // 1. 渲染用户消息（变量校验不通过时不产生模型调用，也不写运行记录）
        String userPrompt = AgentPromptRenderer.renderUserPrompt(config, request.getVariables());
        // 1.1 会话记忆（若开启）：校验 endUser / sessionKey、加会话串行锁并加载活动视图历史
        AgentSessionManager.PreparedSession session = sessionManager.prepare(agent, version, config, context, request);

        // 2. 先写 RUNNING 运行记录（独立事务；失败不影响主流程）
        Date start = new Date();
        AiAgentRun run = beginRun(agent, version, request, context, start, userPrompt);
        String runId = run == null ? null : String.valueOf(run.getRunId());
        try {
            // 3. 解析模型：显式指定必须在允许列表内；解析失败明确报错，不降级
            String requested = StringUtils.trimToNull(request.getRequestedModelCode());
            String defaultModelCode = config.getModel().getDefaultModelCode();
            List<String> allowed = config.getModel().getAllowedModelCodes();
            if (requested != null && (allowed == null || !allowed.contains(requested))) {
                throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_NOT_ALLOWED, "模型[" + requested + "]不在该智能体允许的模型范围内");
            }
            AiResolvedModel resolved;
            try {
                resolved = modelResolver.resolve(AiSceneCode.AGENT.getCode(), requested, defaultModelCode);
            } catch (ServiceException e) {
                throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_UNAVAILABLE, e.getMessage());
            }
            if (config.getModel().getMaxTokens() != null && resolved.getMaxOutputTokens() != null
                && config.getModel().getMaxTokens() > resolved.getMaxOutputTokens()) {
                throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_UNAVAILABLE, "智能体最大输出 token 超过模型硬上限");
            }

            // 4. 输出格式与 Schema
            AiAgentOutputFormat format = AiAgentOutputFormat.ofCode(config.getOutput().getFormat());
            if (format == null) {
                format = AiAgentOutputFormat.TEXT;
            }
            boolean jsonMode = format == AiAgentOutputFormat.JSON;
            JsonNode schemaNode = null;
            String systemPrompt = config.getSystemPrompt();
            if (jsonMode) {
                try {
                    schemaNode = JsonUtils.getObjectMapper().readTree(config.getOutput().getSchema());
                } catch (Exception e) {
                    throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "智能体的 JSON Schema 配置损坏");
                }
                systemPrompt = systemPrompt + "\n\n输出要求：只输出一个 JSON 对象，不要输出 markdown 代码块或任何解释文字。"
                    + "必须严格符合以下 JSON Schema：\n" + config.getOutput().getSchema();
            }

            // 4.1 长期记忆（若开启）：自动注入 memory_* 工具与索引（scope 与会话一致但不含 sessionKey）
            List<ToolCallback> toolCallbacks = List.of();
            if (config.getMemory() != null && Boolean.TRUE.equals(config.getMemory().getEnabled())) {
                AgentSessionManager.AgentScope scope = sessionManager.resolveScope(agent, context, request);
                AiAgentMemoryToolFactory.MemoryToolContext memoryCtx = memoryToolFactory.context(
                    scope, agent, run == null ? null : run.getRunId(), config.getMemory());
                toolCallbacks = memoryToolFactory.create(memoryCtx);
                String index = memoryToolFactory.renderIndex(memoryCtx);
                StringBuilder extra = new StringBuilder();
                extra.append("\n\n长期记忆：你可以使用 memory_* 工具读取、检索和维护当前用户的长期记忆。长期记忆可能已过时，使用前请结合当前对话核实；")
                    .append("不要记录临时任务细节、可从代码或仓库推导的内容。");
                if (!index.isEmpty()) {
                    extra.append("\n当前长期记忆索引（key 与描述；详情用 memory_view 查看）：\n").append(index);
                }
                systemPrompt = systemPrompt + extra;
            }

            // 5. 调模型（JSON 模式最多一次修复重试），累计两次尝试的 token 用量
            int maxAttempts = jsonMode ? 2 : 1;
            AiChatResult lastResult = null;
            String outputText = null;
            Map<String, Object> data = null;
            String lastProblem = null;
            Integer promptTokens = null;
            Integer completionTokens = null;
            Integer totalTokens = null;
            for (int attempt = 0; attempt < maxAttempts; attempt++) {
                String attemptPrompt = userPrompt;
                if (attempt > 0) {
                    attemptPrompt = userPrompt + "\n\n上一次输出不合法：" + lastProblem
                        + "。请重新只输出一个符合上述 JSON Schema 的 JSON 对象，不要输出任何其他文字。";
                }
                AiChatResult chatResult;
                try {
                    chatResult = chatGateway.chat(AiChatCommand.builder()
                        .model(resolved)
                        .systemPrompt(systemPrompt)
                        .userPrompt(attemptPrompt)
                        .temperature(config.getModel().getTemperature())
                        .topP(config.getModel().getTopP())
                        .maxTokens(config.getModel().getMaxTokens())
                        .jsonObject(jsonMode)
                        .history(session == null ? null : session.history())
                        .toolCallbacks(toolCallbacks)
                        .build());
                } catch (AiAgentInvokeException e) {
                    throw e;
                } catch (Exception e) {
                    log.warn("智能体调用模型异常，agentCode={}, trace=no", agent.getAgentCode(), e);
                    throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_CALL_FAILED, "模型调用失败，请稍后重试");
                }
                lastResult = chatResult;
                promptTokens = addTokens(promptTokens, chatResult.getPromptTokens());
                completionTokens = addTokens(completionTokens, chatResult.getCompletionTokens());
                totalTokens = addTokens(totalTokens, chatResult.getTotalTokens());
                outputText = chatResult.getText();
                if (!jsonMode) {
                    break;
                }
                JsonNode parsed = AgentOutputParser.parseObject(outputText);
                if (parsed == null) {
                    lastProblem = "输出不是合法 JSON 对象";
                } else {
                    List<String> errors = AgentJsonSchemaValidator.validate(schemaNode, parsed);
                    if (errors.isEmpty()) {
                        data = AgentOutputParser.toMap(parsed);
                        break;
                    }
                    lastProblem = "输出不符合 JSON Schema：" + String.join("；", errors.subList(0, Math.min(3, errors.size())));
                }
                if (attempt == maxAttempts - 1) {
                    throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_OUTPUT_INVALID, lastProblem);
                }
            }

            // 6. 运行成功：补全模型快照、用量与（仅调试）输出文本
            long durationMs = System.currentTimeMillis() - start.getTime();
            AiAgentUsage usage = (promptTokens != null || completionTokens != null || totalTokens != null)
                ? AiAgentUsage.builder().promptTokens(promptTokens).completionTokens(completionTokens).totalTokens(totalTokens).build() : null;
            // 会话记忆：写入本轮 user / assistant 事件，并按版本配置执行上下文压缩
            if (session != null) {
                sessionManager.appendTurn(session, userPrompt, outputText,
                    StringUtils.isNotBlank(request.getRequestId()) ? request.getRequestId() : runId);
                sessionManager.compactIfNeeded(session, config, resolved);
            }
            finishRunSuccess(run, resolved, config, lastResult, outputText, promptTokens, completionTokens, totalTokens, durationMs);
            sessionManager.release(session);
            return AiAgentInvokeResult.builder()
                .runId(runId)
                .agentCode(agent.getAgentCode())
                .versionNo(version.getVersionNo())
                .text(outputText)
                .data(data)
                .modelCode(resolved.getModelCode())
                .usage(usage)
                .finishReason(lastResult == null ? null : lastResult.getFinishReason())
                .durationMs(durationMs)
                .build();
        } catch (AiAgentInvokeException e) {
            e.setRunId(runId);
            finishRunFailed(run, e.getErrorCode(), e.getMessage(), System.currentTimeMillis() - start.getTime());
            sessionManager.release(session);
            throw e;
        } catch (Exception e) {
            log.error("智能体执行异常，agentCode={}, runId={}", agent.getAgentCode(), runId, e);
            AiAgentInvokeException wrapped = new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "智能体执行异常，请联系管理员");
            wrapped.setRunId(runId);
            finishRunFailed(run, AiAgentErrorCode.AGENT_INTERNAL_ERROR, wrapped.getMessage(), System.currentTimeMillis() - start.getTime());
            sessionManager.release(session);
            throw wrapped;
        }
    }

    /**
     * 写入 RUNNING 运行记录（异常只记 warn，不影响主流程）
     *
     * @param agent        智能体
     * @param version      版本
     * @param request      请求
     * @param context      调用来源
     * @param start        开始时间
     * @param renderedUser 渲染后的用户消息
     * @return 已插入的运行记录；插入失败返回 null
     */
    private AiAgentRun beginRun(AiAgent agent, AiAgentVersion version, AiAgentInvokeRequest request,
                                AiAgentCallContext context, Date start, String renderedUser) {
        AiAgentRun run = new AiAgentRun();
        run.setTraceId(MDC.get("traceId"));
        run.setAgentId(agent.getAgentId());
        run.setAgentCode(agent.getAgentCode());
        run.setVersionId(version.getVersionId());
        run.setVersionNo(version.getVersionNo());
        AiAgentCallerType callerType = context.getCallerType() == null ? AiAgentCallerType.SERVICE : context.getCallerType();
        run.setCallerType(callerType.getCode());
        run.setCallerId(context.getCallerId());
        String callerName = StringUtils.isNotBlank(context.getCallerName()) ? context.getCallerName() : request.getCallerName();
        run.setCallerName(truncate(callerName, 100));
        run.setRequestId(truncate(request.getRequestId(), 64));
        run.setBizKey(truncate(request.getBizKey(), 100));
        run.setStatus(AiAgentRunStatus.RUNNING.getCode());
        run.setStartTime(start);
        run.setCreateTime(start);
        run.setCreateBy(context.getCreateBy());
        if (callerType == AiAgentCallerType.ADMIN_DEBUG) {
            // 仅管理端调试保存输入快照（截断），内部 / 外部调用只存元数据
            run.setInputText(truncate(renderedUser, aiProperties.getDebugContentMaxChars()));
        }
        try {
            runMapper.insert(run);
            return run;
        } catch (Exception e) {
            log.warn("写入智能体运行记录失败（不影响调用），agentCode={}, error={}", agent.getAgentCode(), e.getClass().getSimpleName());
            return null;
        }
    }

    /**
     * 更新运行记录为成功
     *
     * @param run              运行记录
     * @param resolved         实际使用的模型
     * @param config           智能体配置
     * @param chatResult       最后一次模型结果
     * @param outputText       模型输出文本
     * @param promptTokens     累计输入 token
     * @param completionTokens 累计输出 token
     * @param totalTokens      累计总 token
     * @param durationMs       端到端耗时
     */
    private void finishRunSuccess(AiAgentRun run, AiResolvedModel resolved, AgentConfigDTO config, AiChatResult chatResult,
                                  String outputText, Integer promptTokens, Integer completionTokens, Integer totalTokens,
                                  long durationMs) {
        if (run == null) {
            return;
        }
        AiAgentRun update = new AiAgentRun();
        update.setRunId(run.getRunId());
        update.setStatus(AiAgentRunStatus.SUCCESS.getCode());
        update.setFinishTime(new Date());
        update.setDurationMs((int) Math.min(Integer.MAX_VALUE, durationMs));
        update.setModelCode(resolved.getModelCode());
        update.setModelName(resolved.getModelName());
        update.setProviderId(resolved.getProviderId());
        update.setUpstreamModel(resolved.getUpstreamModel());
        update.setFinishReason(chatResult == null ? null : truncate(chatResult.getFinishReason(), 32));
        update.setPromptTokens(promptTokens);
        update.setCompletionTokens(completionTokens);
        update.setTotalTokens(totalTokens);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("temperature", config.getModel().getTemperature());
        params.put("topP", config.getModel().getTopP());
        params.put("maxTokens", config.getModel().getMaxTokens());
        params.put("outputFormat", config.getOutput().getFormat());
        try {
            update.setRequestParamsJson(JsonUtils.toJsonString(params));
        } catch (Exception ignored) {
            // 参数快照序列化失败不影响主流程
        }
        if (AiAgentCallerType.ADMIN_DEBUG.getCode().equals(run.getCallerType())) {
            update.setOutputText(truncate(outputText, aiProperties.getDebugContentMaxChars()));
        }
        try {
            runMapper.updateById(update);
        } catch (Exception e) {
            log.warn("更新智能体运行记录失败（成功），runId={}", run.getRunId());
        }
    }

    /**
     * 更新运行记录为失败
     *
     * @param run        运行记录
     * @param errorCode  错误码
     * @param message    错误信息
     * @param durationMs 耗时
     */
    private void finishRunFailed(AiAgentRun run, AiAgentErrorCode errorCode, String message, long durationMs) {
        if (run == null) {
            return;
        }
        AiAgentRun update = new AiAgentRun();
        update.setRunId(run.getRunId());
        update.setStatus(AiAgentRunStatus.FAILED.getCode());
        update.setErrorCode(errorCode == null ? null : errorCode.name());
        update.setErrorMsg(truncate(message, 500));
        update.setFinishTime(new Date());
        update.setDurationMs((int) Math.min(Integer.MAX_VALUE, durationMs));
        try {
            runMapper.updateById(update);
        } catch (Exception e) {
            log.warn("更新智能体运行记录失败（失败），runId={}", run.getRunId());
        }
    }

    /**
     * 累计 nullable token 数
     *
     * @param total 已累计值
     * @param value 本次值
     * @return 合计
     */
    private Integer addTokens(Integer total, Integer value) {
        if (value == null) {
            return total;
        }
        return total == null ? value : total + value;
    }

    /**
     * 截断字符串
     *
     * @param text 原文本
     * @param max  最大长度
     * @return 截断后的文本（text 为空返回 null）
     */
    private String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        if (max <= 0 || text.length() <= max) {
            return text;
        }
        return text.substring(0, max);
    }
}
