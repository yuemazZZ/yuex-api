package cn.axdxa.biz.ai.gateway;

import cn.axdxa.biz.ai.config.AiProperties;
import cn.axdxa.biz.ai.domain.AiProvider;
import cn.axdxa.biz.ai.domain.dto.AiResolvedModel;
import cn.axdxa.biz.ai.enums.AiProviderProtocol;
import cn.axdxa.biz.ai.mapper.AiProviderMapper;
import cn.axdxa.biz.ai.security.AiCredentialCipher;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.service.ai.AiAgentErrorCode;
import cn.axdxa.common.core.service.ai.AiAgentInvokeException;
import io.micrometer.observation.ObservationRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.setup.OpenAiSetup;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.io.InterruptedIOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * AI 模型对话调用网关实现（OpenAI 兼容协议）
 *
 * <p>按数据库中的供应商配置动态构造 Spring AI ChatModel（不用 starter 自动配置，不把数据库配置变成 Bean）。
 * 凭据只在发起请求前瞬时解密，不进入日志与异常信息。每次调用前先经过进程内并发闸门，
 * 超时、失败都转换为带稳定错误码的 {@link AiAgentInvokeException}。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiChatGatewayImpl implements IAiChatGateway {

    /** 调用模型配置 */
    private final AiProperties aiProperties;

    /** 供应商数据访问层（取凭据密文） */
    private final AiProviderMapper providerMapper;

    /** 凭据加解密组件 */
    private final AiCredentialCipher credentialCipher;

    /** 进程内模型调用并发闸门（虚拟线程下仍需要，避免阻塞式调用打满上游配额） */
    private Semaphore concurrencyGate;

    /**
     * 初始化并发闸门
     */
    @PostConstruct
    public void init() {
        int permits = Math.max(1, aiProperties.getMaxConcurrentCalls());
        this.concurrencyGate = new Semaphore(permits, true);
    }

    /**
     * 使用已解析的模型执行一次非流式对话
     *
     * @param command 对话命令
     * @return 模型输出与用量
     */
    @Override
    public AiChatResult chat(AiChatCommand command) {
        AiResolvedModel model = command == null ? null : command.getModel();
        if (model == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_UNAVAILABLE, "未提供可用的模型");
        }
        // 1. 并发闸门：拿不到立即失败，不无限排队
        boolean acquired;
        try {
            acquired = concurrencyGate.tryAcquire(1, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_BUSY, "模型调用繁忙，请稍后重试");
        }
        if (!acquired) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_BUSY, "模型调用繁忙，请稍后重试");
        }
        try {
            return doChat(command, model);
        } finally {
            concurrencyGate.release();
        }
    }

    /**
     * 真正发起模型调用（已持有并发许可）
     *
     * @param command 对话命令
     * @param model   已解析模型
     * @return 模型输出与用量
     */
    private AiChatResult doChat(AiChatCommand command, AiResolvedModel model) {
        try {
            OpenAiChatModel chatModel = buildChatModel(model);
            Prompt prompt = buildPrompt(command, model);
            if (command.getToolCallbacks() == null || command.getToolCallbacks().isEmpty()) {
                return readResponse(chatModel.call(prompt));
            }
            return readResponse(callWithTools(chatModel, prompt, model));
        } catch (AiAgentInvokeException e) {
            throw e;
        } catch (Exception e) {
            throw translateException(e, model);
        }
    }

    /**
     * 使用已解析的模型执行一次流式对话（同步等待流结束后返回完整结果与用量）
     *
     * @param command  对话命令
     * @param listener 增量文本回调
     * @return 完整输出文本与用量
     */
    @Override
    public AiChatResult streamChat(AiChatCommand command, AiChatStreamListener listener) {
        AiResolvedModel model = command == null ? null : command.getModel();
        if (model == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_UNAVAILABLE, "未提供可用的模型");
        }
        boolean acquired;
        try {
            acquired = concurrencyGate.tryAcquire(1, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_BUSY, "模型调用繁忙，请稍后重试");
        }
        if (!acquired) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_BUSY, "模型调用繁忙，请稍后重试");
        }
        try {
            OpenAiChatModel chatModel = buildChatModel(model);
            Prompt prompt = buildPrompt(command, model);
            int timeoutSeconds = Math.max(1, aiProperties.getChatTimeoutSeconds());
            if (command.getToolCallbacks() != null && !command.getToolCallbacks().isEmpty()) {
                // 工具调用 + 流式：ChatModel.stream 本身不执行工具循环，这里用 ChatClient + ToolCallingAdvisor
                // 由 Advisor 处理“流式聚合 → 执行工具 → 回灌模型 → 继续流式”，保持逐 token 回调。
                ChatClient chatClient = ChatClient.builder(chatModel)
                    .defaultAdvisors(ToolCallingAdvisor.builder().build())
                    .build();
                StringBuilder text = new StringBuilder();
                Integer[] promptTokens = new Integer[1];
                Integer[] completionTokens = new Integer[1];
                Integer[] totalTokens = new Integer[1];
                String[] finishReason = new String[1];
                chatClient.prompt(prompt).stream().chatResponse()
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .doOnNext(response -> {
                        if (response == null) {
                            return;
                        }
                        if (response.getMetadata() != null && response.getMetadata().getUsage() != null) {
                            Usage usage = response.getMetadata().getUsage();
                            if (usage.getPromptTokens() != null) {
                                promptTokens[0] = usage.getPromptTokens();
                            }
                            if (usage.getCompletionTokens() != null) {
                                completionTokens[0] = usage.getCompletionTokens();
                            }
                            if (usage.getTotalTokens() != null) {
                                totalTokens[0] = usage.getTotalTokens();
                            }
                        }
                        Generation generation = response.getResult();
                        if (generation == null) {
                            return;
                        }
                        if (generation.getMetadata() != null && generation.getMetadata().getFinishReason() != null) {
                            finishReason[0] = generation.getMetadata().getFinishReason();
                        }
                        String delta = generation.getOutput() == null ? null : generation.getOutput().getText();
                        if (delta != null && !delta.isEmpty()) {
                            text.append(delta);
                            if (listener != null) {
                                listener.onDelta(delta);
                            }
                        }
                    })
                    .blockLast(Duration.ofSeconds(timeoutSeconds));
                if (text.length() == 0) {
                    throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_CALL_FAILED, "模型未返回任何结果");
                }
                return AiChatResult.builder()
                    .text(text.toString())
                    .promptTokens(promptTokens[0])
                    .completionTokens(completionTokens[0])
                    .totalTokens(totalTokens[0])
                    .finishReason(finishReason[0])
                    .build();
            }
            StreamCollector collector = new StreamCollector(listener);
            chatModel.stream(prompt)
                .doOnNext(collector::accept)
                .doOnError(collector::fail)
                .doOnComplete(() -> collector.completed = true)
                .blockLast(Duration.ofSeconds(timeoutSeconds));
            if (collector.listenerError != null) {
                // 下游回调（如 SSE 连接已断开）抛错：不向客户端重复发送，直接失败结束
                throw collector.listenerError;
            }
            if (collector.error != null) {
                throw translateException(collector.error, model);
            }
            if (!collector.completed) {
                // 超时或流在正常完成信号前结束（blockLast 超时会抛 IllegalStateException，这里兜底）
                throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_TIMEOUT, "模型调用超时，请稍后重试");
            }
            if (collector.text.length() == 0) {
                throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_CALL_FAILED, "模型未返回任何结果");
            }
            return AiChatResult.builder()
                .text(collector.text.toString())
                .promptTokens(collector.promptTokens)
                .completionTokens(collector.completionTokens)
                .totalTokens(collector.totalTokens)
                .finishReason(collector.finishReason)
                .build();
        } catch (AiAgentInvokeException e) {
            throw e;
        } catch (Exception e) {
            throw translateException(e, model);
        } finally {
            concurrencyGate.release();
        }
    }

    /**
     * 流式收集器（收集增量文本、用量、结束原因；在模型客户端回调线程中更新）
     */
    private static final class StreamCollector {
        /** 外部增量回调 */
        final AiChatStreamListener listener;
        /** 完整文本缓冲 */
        final StringBuilder text = new StringBuilder();
        /** 结束原因 */
        String finishReason;
        /** 输入 token 数 */
        Integer promptTokens;
        /** 输出 token 数 */
        Integer completionTokens;
        /** 合计 token 数 */
        Integer totalTokens;
        /** 回调抛出的异常（需要中止流并转成失败） */
        RuntimeException listenerError;
        /** 是否已正常收到完成信号 */
        volatile boolean completed;
        /** 上游错误 */
        volatile Throwable error;

        /**
         * 构造收集器
         *
         * @param listener 外部回调（可空）
         */
        StreamCollector(AiChatStreamListener listener) {
            this.listener = listener;
        }

        /**
         * 记录上游错误
         *
         * @param t 错误
         */
        void fail(Throwable t) {
            this.error = t;
        }

        /**
         * 处理一个响应块
         *
         * @param response 模型响应块
         */
        void accept(ChatResponse response) {
            if (response == null) {
                return;
            }
            if (response.getMetadata() != null && response.getMetadata().getUsage() != null) {
                Usage usage = response.getMetadata().getUsage();
                promptTokens = usage.getPromptTokens();
                completionTokens = usage.getCompletionTokens();
                totalTokens = usage.getTotalTokens();
            }
            Generation generation = response.getResult();
            if (generation == null) {
                return;
            }
            if (generation.getMetadata() != null && generation.getMetadata().getFinishReason() != null) {
                finishReason = generation.getMetadata().getFinishReason();
            }
            String delta = generation.getOutput() == null ? null : generation.getOutput().getText();
            if (delta != null && !delta.isEmpty()) {
                text.append(delta);
                if (listener != null && listenerError == null) {
                    try {
                        listener.onDelta(delta);
                    } catch (RuntimeException e) {
                        listenerError = e;
                        throw e;
                    }
                }
            }
        }
    }

    /**
     * 校验模型协议并解密供应商凭据
     *
     * @param model 已解析模型
     * @return 明文 API Key（仅局部变量，不落日志）
     */
    private String resolveApiKey(AiResolvedModel model) {
        if (AiProviderProtocol.ofCode(model.getProtocol()) == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_UNAVAILABLE, "不支持的模型供应商协议");
        }
        AiProvider provider = providerMapper.selectById(model.getProviderId());
        if (provider == null || provider.getCredentialCiphertext() == null || provider.getCredentialCiphertext().isBlank()) {
            throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_UNAVAILABLE, "模型供应商未配置可用凭据");
        }
        try {
            return credentialCipher.decrypt(model.getProviderId(), provider.getCredentialCiphertext());
        } catch (ServiceException e) {
            throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_UNAVAILABLE, "模型供应商凭据不可用，请联系管理员");
        }
    }

    /**
     * 按模型解析结果动态构造 ChatModel
     *
     * @param model 已解析模型
     * @return Spring AI ChatModel
     */
    private OpenAiChatModel buildChatModel(AiResolvedModel model) {
        String apiKey = resolveApiKey(model);
        int timeoutSeconds = Math.max(1, aiProperties.getChatTimeoutSeconds());
        var client = OpenAiSetup.setupSyncClient(
            model.getBaseUrl(), apiKey, null, null, null, null,
            false, false, model.getUpstreamModel(), Duration.ofSeconds(timeoutSeconds), 0,
            null, null, ObservationRegistry.NOOP, null, List.of());
        OpenAiChatOptions.Builder options = OpenAiChatOptions.builder()
            .model(model.getUpstreamModel())
            .maxRetries(0);
        BigDecimal temperature = model.getDefaultTemperature();
        if (temperature != null) {
            options.temperature(temperature.doubleValue());
        }
        BigDecimal topP = model.getDefaultTopP();
        if (topP != null) {
            options.topP(topP.doubleValue());
        }
        if (model.getMaxOutputTokens() != null) {
            options.maxTokens(model.getMaxOutputTokens());
        }
        return OpenAiChatModel.builder()
            .openAiClient(client)
            .options(options.build())
            .build();
    }

    /**
     * 按命令覆盖默认参数并组装 system / user 消息
     *
     * @param command 对话命令
     * @param model   已解析模型
     * @return Prompt
     */
    private Prompt buildPrompt(AiChatCommand command, AiResolvedModel model) {
        OpenAiChatOptions.Builder options = OpenAiChatOptions.builder()
            .model(model.getUpstreamModel())
            .maxRetries(0);
        BigDecimal temperature = command.getTemperature() != null ? command.getTemperature() : model.getDefaultTemperature();
        if (temperature != null) {
            options.temperature(temperature.doubleValue());
        }
        BigDecimal topP = command.getTopP() != null ? command.getTopP() : model.getDefaultTopP();
        if (topP != null) {
            options.topP(topP.doubleValue());
        }
        Integer maxTokens = command.getMaxTokens() != null ? command.getMaxTokens() : model.getMaxOutputTokens();
        if (maxTokens != null) {
            options.maxTokens(maxTokens);
        }
        if (command.isJsonObject()) {
            options.responseFormat(OpenAiChatModel.ResponseFormat.builder()
                .type(OpenAiChatModel.ResponseFormat.Type.JSON_OBJECT)
                .build());
        }
        if (command.getToolCallbacks() != null && !command.getToolCallbacks().isEmpty()) {
            options.toolCallbacks(command.getToolCallbacks());
        }
        List<Message> messages = new ArrayList<>();
        if (command.getSystemPrompt() != null && !command.getSystemPrompt().isBlank()) {
            messages.add(new SystemMessage(command.getSystemPrompt()));
        }
        if (command.getHistory() != null) {
            messages.addAll(command.getHistory());
        }
        messages.add(new UserMessage(command.getUserPrompt() == null ? "" : command.getUserPrompt()));
        return new Prompt(messages, options.build());
    }

    /**
     * 在 ChatModel 层执行工具调用循环（ChatModel.call 本身不执行工具；Spring AI 2.1 的自动循环在 ChatClient Advisor 中）
     *
     * @param chatModel 模型
     * @param prompt    初始 Prompt（options 内带 toolCallbacks）
     * @param model     已解析模型（错误信息用）
     * @return 最终（非工具）ChatResponse；usage 为多轮累计
     */
    private ChatResponse callWithTools(OpenAiChatModel chatModel, Prompt prompt, AiResolvedModel model) {
        ToolCallingManager toolCallingManager = ToolCallingManager.builder().build();
        int maxRounds = Math.max(1, aiProperties.getMaxToolIterations());
        int timeoutSeconds = Math.max(1, aiProperties.getChatTimeoutSeconds());
        long deadlineNanos = System.nanoTime() + timeoutSeconds * 1_000_000_000L;
        ChatResponse response = null;
        for (int round = 0; round <= maxRounds; round++) {
            if (round > 0 && System.nanoTime() > deadlineNanos) {
                throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_TIMEOUT, "模型调用超时（工具调用轮次超过总时间预算）");
            }
            response = chatModel.call(prompt);
            if (response == null) {
                throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_CALL_FAILED, "模型未返回任何结果");
            }
            if (!response.hasToolCalls()) {
                return response;
            }
            if (round == maxRounds) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR,
                    "工具调用次数超过上限 " + maxRounds + "，已中止本次调用");
            }
            ToolExecutionResult result = toolCallingManager.executeToolCalls(prompt, response);
            prompt = new Prompt(result.conversationHistory(), prompt.getOptions());
        }
        return response;
    }

    /**
     * 读取非流式响应
     *
     * @param response ChatResponse
     * @return 调用结果
     */
    private AiChatResult readResponse(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.MODEL_CALL_FAILED, "模型未返回任何结果");
        }
        Generation generation = response.getResult();
        String text = generation.getOutput().getText();
        String finishReason = generation.getMetadata() == null ? null : generation.getMetadata().getFinishReason();
        Integer promptTokens = null;
        Integer completionTokens = null;
        Integer totalTokens = null;
        if (response.getMetadata() != null && response.getMetadata().getUsage() != null) {
            Usage usage = response.getMetadata().getUsage();
            promptTokens = usage.getPromptTokens();
            completionTokens = usage.getCompletionTokens();
            totalTokens = usage.getTotalTokens();
        }
        return AiChatResult.builder()
            .text(text)
            .promptTokens(promptTokens)
            .completionTokens(completionTokens)
            .totalTokens(totalTokens)
            .finishReason(finishReason)
            .build();
    }

    /**
     * 把底层异常翻译成带稳定错误码的业务异常
     *
     * @param e     底层异常
     * @param model 已解析模型
     * @return 业务异常
     */
    private AiAgentInvokeException translateException(Throwable e, AiResolvedModel model) {
        if (e instanceof java.util.concurrent.TimeoutException || isTimeout(e)) {
            return new AiAgentInvokeException(AiAgentErrorCode.MODEL_TIMEOUT, "模型调用超时，请稍后重试", e);
        }
        log.warn("AI 模型调用失败，modelCode={}, error={}", model.getModelCode(), e.getClass().getSimpleName());
        return new AiAgentInvokeException(AiAgentErrorCode.MODEL_CALL_FAILED, "模型调用失败，请稍后重试或联系管理员", e);
    }

    /**
     * 判断异常链中是否包含超时
     *
     * @param throwable 异常
     * @return 是否超时
     */
    private boolean isTimeout(Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth < 10) {
            if (current instanceof java.net.SocketTimeoutException || current instanceof InterruptedIOException
                || current.getClass().getSimpleName().contains("Timeout")) {
                return true;
            }
            current = current.getCause();
            depth++;
        }
        return false;
    }
}
