package cn.axdxa.biz.ai.agent.service;

import cn.axdxa.biz.ai.agent.domain.dto.AiAgentCallContext;
import cn.axdxa.common.core.service.ai.AiAgentInvokeRequest;
import cn.axdxa.common.core.service.ai.AiAgentInvokeResult;
import cn.axdxa.common.core.service.ai.AiAgentStreamEvent;

import java.util.Map;
import java.util.concurrent.Flow;

/**
 * 智能体运行时 Service 接口（后端服务 / 外部 HTTP / 管理端调试共用）
 *
 * @author axdxa
 * @date 2026-12-22
 */
public interface IAiAgentRuntime {

    /**
     * 后端服务调用（调用来源 SERVICE，读取已发布版本）
     *
     * @param request 调用请求
     * @return 调用结果
     */
    AiAgentInvokeResult invoke(AiAgentInvokeRequest request);

    /**
     * 带调用来源上下文调用（外部 HTTP 使用，读取已发布版本）
     *
     * @param request 调用请求
     * @param context 调用来源上下文
     * @return 调用结果
     */
    AiAgentInvokeResult invoke(AiAgentInvokeRequest request, AiAgentCallContext context);

    /**
     * 管理端调试当前草稿（不改变发布指针，允许未发布 / 已停用的智能体）
     *
     * @param agentId            智能体ID
     * @param variables          提示词变量
     * @param requestedModelCode 可选：显式指定模型编码
     * @param sessionKey         会话编号（草稿开启会话记忆时必填）
     * @return 调用结果
     */
    AiAgentInvokeResult debugDraft(Long agentId, Map<String, Object> variables, String requestedModelCode, String sessionKey);

    /**
     * 流式调用（带调用来源上下文，读取已发布版本）
     *
     * <p>返回的事件流先推送若干 {@code delta}，最后推送一个 {@code done} 或 {@code error}。
     * 订阅即触发模型调用；业务失败通过 {@code error} 事件表达，不让订阅抛出业务异常。</p>
     *
     * @param request 调用请求
     * @param context 调用来源上下文
     * @return 事件流发布者
     */
    Flow.Publisher<AiAgentStreamEvent> stream(AiAgentInvokeRequest request, AiAgentCallContext context);

    /**
     * 管理端调试当前草稿（流式，不改变发布指针）
     *
     * @param agentId            智能体ID
     * @param variables          提示词变量
     * @param requestedModelCode 可选：显式指定模型编码
     * @param sessionKey         会话编号（草稿开启会话记忆时必填）
     * @return 事件流发布者
     */
    Flow.Publisher<AiAgentStreamEvent> debugDraftStream(Long agentId, Map<String, Object> variables, String requestedModelCode, String sessionKey);
}
