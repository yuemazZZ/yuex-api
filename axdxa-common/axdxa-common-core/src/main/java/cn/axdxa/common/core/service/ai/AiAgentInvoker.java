package cn.axdxa.common.core.service.ai;

import java.util.concurrent.Flow;
import java.util.function.Consumer;

/**
 * 智能体调用契约（后端服务使用，实现在 axdxa-biz）
 *
 * <p>后端服务只需注入本接口并传入 agentCode 与提示词变量，不依赖 axdxa-biz 的任何类型。
 * 同步调用已发布、已启用的智能体；失败抛出 {@link AiAgentInvokeException}，调用方按错误码分支。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
public interface AiAgentInvoker {

    /**
     * 同步调用一个已发布、已启用的智能体
     *
     * <p>不要在数据库事务中调用：模型调用属于外部 I/O，可能持续数十秒。</p>
     *
     * @param request 调用请求（agentCode 必填）
     * @return 调用结果（文本 / 结构化数据 / 用量）
     */
    AiAgentInvokeResult invoke(AiAgentInvokeRequest request);

    /**
     * 同步等待一个已发布、已启用的智能体流式生成完成，期间以回调方式接收增量文本
     *
     * <p>回调在本方法返回前被调用（可能来自模型客户端线程）。回调抛出异常会中止上游调用。
     * 方法返回完整结果；失败抛出 {@link AiAgentInvokeException}。没有流式监听的调用方无需使用本方法。</p>
     *
     * @param request  调用请求（agentCode 必填）
     * @param listener 增量文本回调（每次收到一段新增文本调用一次）
     * @return 最终完整结果
     */
    AiAgentInvokeResult invokeStream(AiAgentInvokeRequest request, Consumer<String> listener);

    /**
     * 订阅一个已发布、已启用的智能体的流式生成事件（delta* 后跟一个 done 或 error）
     *
     * <p>使用 JDK 标准 {@link Flow.Publisher}（common-core 不引入 Reactor 依赖）：订阅后开始调用模型，
     * 看不懂的事件以 {@link AiAgentStreamEvent} 分块推送；{@code error} 事件携带错误码，订阅本身不抛业务异常。
     * 调用方取消订阅即中止上游模型调用并记录运行失败。</p>
     *
     * @param request 调用请求（agentCode 必填）
     * @return 事件流发布者（每个订阅独立触发一次模型调用）
     */
    Flow.Publisher<AiAgentStreamEvent> stream(AiAgentInvokeRequest request);
}
