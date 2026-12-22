package cn.axdxa.biz.ai.gateway;

/**
 * AI 模型对话调用网关（P0：把模型目录与 Spring AI 解耦）
 *
 * @author axdxa
 * @date 2026-12-22
 */
public interface IAiChatGateway {

    /**
     * 使用已解析的模型执行一次非流式对话
     *
     * @param command 对话命令（模型、消息与参数）
     * @return 模型输出与用量
     */
    AiChatResult chat(AiChatCommand command);

    /**
     * 使用已解析的模型执行一次流式对话（同步等待流结束后返回完整结果与用量）
     *
     * <p>增量文本片段按到达顺序回调 {@code listener}；流式失败、超时或回调抛错都会以
     * {@code AiAgentInvokeException} 抛出稳定错误码，并确保已释放并发许可。</p>
     *
     * @param command  对话命令（模型、消息与参数）
     * @param listener 增量文本回调（可空表示仅等待完成）
     * @return 完整输出文本与用量
     */
    AiChatResult streamChat(AiChatCommand command, AiChatStreamListener listener);
}
