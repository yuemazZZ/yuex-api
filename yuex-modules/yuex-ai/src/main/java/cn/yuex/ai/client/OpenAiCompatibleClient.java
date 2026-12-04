package cn.yuex.ai.client;

import cn.yuex.ai.config.AiRuntimeConfig;
import cn.yuex.common.core.exception.ServiceException;
import cn.yuex.common.core.utils.StringUtils;
import cn.yuex.common.json.utils.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * OpenAI 兼容协议客户端
 *
 * <p>只依赖 JDK 自带的 {@link HttpClient} + Jackson，不引入 Spring AI / LangChain4j：
 * 目标厂商（DeepSeek、通义千问兼容模式、硅基流动、Ollama/vLLM）都遵循
 * {@code POST {baseUrl}/v1/chat/completions} 这一套协议，换厂商只改参数，不改代码。</p>
 *
 * <p>流式响应按 SSE 逐行解析：{@code data: {...}} 取 {@code choices[0].delta.content}，
 * {@code data: [DONE]} 结束。结尾的 {@code usage} 依赖 {@code stream_options.include_usage=true}，
 * 部分厂商不返回时为 null，不影响对话。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Slf4j
@Component
public class OpenAiCompatibleClient {

    /**
     * 对话补全接口路径（OpenAI 兼容协议）
     */
    private static final String CHAT_COMPLETIONS_PATH = "/v1/chat/completions";

    /**
     * SSE 数据行前缀
     */
    private static final String DATA_PREFIX = "data:";

    /**
     * SSE 结束标记
     */
    private static final String STREAM_DONE = "[DONE]";

    /**
     * 错误响应体最大保留长度（落日志便于排查，避免刷屏）
     */
    private static final int ERROR_BODY_MAX_LENGTH = 500;

    /**
     * HTTP 客户端（连接超时 10 秒，读超时按参数逐次设置）
     */
    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();

    /**
     * 非流式对话
     *
     * @param config   运行时配置
     * @param messages 消息列表（含 system 提示词）
     * @return 模型回答
     */
    public CompletionResult chat(AiRuntimeConfig config, List<LlmMessage> messages) {
        HttpRequest request = buildRequest(config, messages, false);
        try {
            HttpResponse<String> response = httpClient.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            checkStatus(response.statusCode(), response.body());
            return parseResponse(response.body());
        } catch (IOException e) {
            throw new ServiceException("AI 服务调用失败：{}", describe(e));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceException("AI 服务调用被中断");
        }
    }

    /**
     * 流式对话
     *
     * @param config   运行时配置
     * @param messages 消息列表（含 system 提示词）
     * @param onDelta  增量文本回调（由调用方转发给前端 SSE）
     * @return 模型回答（客户端断开时 {@code aborted=true}，content 为已生成部分）
     */
    public CompletionResult chatStream(AiRuntimeConfig config, List<LlmMessage> messages,
                                       Consumer<String> onDelta) {
        HttpRequest request = buildRequest(config, messages, true);
        CompletionResult result = new CompletionResult();
        StringBuilder content = new StringBuilder();
        try {
            HttpResponse<InputStream> response = httpClient.send(request,
                HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String errorBody = readErrorBody(response.body());
                throw new ServiceException("AI 服务返回异常（HTTP {}）：{}", response.statusCode(), errorBody);
            }
            try (InputStream inputStream = response.body();
                 BufferedReader reader = new BufferedReader(
                     new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String data = extractData(line);
                    if (data == null) {
                        continue;
                    }
                    if (STREAM_DONE.equals(data)) {
                        break;
                    }
                    JsonNode node = readTree(data);
                    appendDelta(node, content, onDelta);
                    fillUsage(node.path("usage"), result);
                }
            }
        } catch (StreamAbortedException e) {
            // 前端断开：保留已生成内容，交给上层落库并结束本次任务
            log.info("AI 流式输出被中断：{}", e.getMessage());
            result.setAborted(true);
        } catch (IOException e) {
            throw new ServiceException("AI 服务响应读取失败：{}", describe(e));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceException("AI 服务调用被中断");
        }
        result.setContent(content.toString());
        return result;
    }

    /**
     * 构建 HTTP 请求
     *
     * @param config   运行时配置
     * @param messages 消息列表
     * @param stream   是否流式
     * @return HTTP 请求
     */
    private HttpRequest buildRequest(AiRuntimeConfig config, List<LlmMessage> messages, boolean stream) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", config.getModel());
        body.put("messages", toRequestMessages(messages));
        body.put("temperature", config.getTemperature());
        body.put("max_tokens", config.getMaxTokens());
        body.put("stream", stream);
        if (stream) {
            // 让模型在流式结尾返回 token 用量；不支持的厂商会忽略该字段
            body.put("stream_options", Map.of("include_usage", true));
        }
        String json = JsonUtils.toJsonString(body);
        long timeoutSeconds = Math.max(10L, config.getRequestTimeout() == null ? 120L : config.getRequestTimeout());
        return HttpRequest.newBuilder()
            .uri(URI.create(config.getBaseUrl() + CHAT_COMPLETIONS_PATH))
            .timeout(Duration.ofSeconds(timeoutSeconds))
            .header("Content-Type", "application/json")
            .header("Accept", stream ? "text/event-stream" : "application/json")
            .header("Authorization", "Bearer " + config.getApiKey())
            .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
            .build();
    }

    /**
     * 转换为协议要求的 messages 数组
     *
     * @param messages 消息列表
     * @return 请求体结构
     */
    private List<Map<String, String>> toRequestMessages(List<LlmMessage> messages) {
        List<Map<String, String>> list = new ArrayList<>(messages.size());
        for (LlmMessage message : messages) {
            Map<String, String> item = new LinkedHashMap<>(2);
            item.put("role", message.getRole());
            item.put("content", message.getContent());
            list.add(item);
        }
        return list;
    }

    /**
     * 解析非流式响应
     *
     * @param body 响应体
     * @return 回答结果
     */
    private CompletionResult parseResponse(String body) {
        JsonNode root = readTree(body);
        JsonNode choices = root.path("choices");
        if (!choices.isArray() || choices.isEmpty()) {
            throw new ServiceException("AI 服务返回内容为空：{}",
                StringUtils.abbreviate(body, ERROR_BODY_MAX_LENGTH));
        }
        CompletionResult result = new CompletionResult();
        JsonNode firstChoice = choices.get(0);
        result.setContent(firstChoice.path("message").path("content").asText(""));
        result.setFinishReason(firstChoice.path("finish_reason").asText(""));
        fillUsage(root.path("usage"), result);
        return result;
    }

    /**
     * 解析并追加一段增量文本
     *
     * @param node    单个 SSE 数据块
     * @param content 已生成内容
     * @param onDelta 增量回调
     */
    private void appendDelta(JsonNode node, StringBuilder content, Consumer<String> onDelta) {
        JsonNode choices = node.path("choices");
        if (!choices.isArray() || choices.isEmpty()) {
            return;
        }
        String delta = choices.get(0).path("delta").path("content").asText("");
        if (StringUtils.isEmpty(delta)) {
            return;
        }
        content.append(delta);
        // 前端断开时监听器会抛 StreamAbortedException，由外层捕获并停止读取
        onDelta.accept(delta);
    }

    /**
     * 填充 token 用量
     *
     * @param usage  usage 节点
     * @param result 结果对象
     */
    private void fillUsage(JsonNode usage, CompletionResult result) {
        if (usage == null || usage.isMissingNode() || usage.isNull()) {
            return;
        }
        result.setPromptTokens(usage.path("prompt_tokens").asInt(0));
        result.setCompletionTokens(usage.path("completion_tokens").asInt(0));
        result.setTotalTokens(usage.path("total_tokens").asInt(0));
    }

    /**
     * 提取 SSE 数据行内容
     *
     * @param line 原始行
     * @return data 内容；非 data 行（event/id/注释/空行）返回 null
     */
    private String extractData(String line) {
        if (StringUtils.isEmpty(line) || !line.startsWith(DATA_PREFIX)) {
            return null;
        }
        String data = line.substring(DATA_PREFIX.length()).trim();
        return data.isEmpty() ? null : data;
    }

    /**
     * 校验 HTTP 状态码
     *
     * @param status HTTP 状态码
     * @param body   响应体
     */
    private void checkStatus(int status, String body) {
        if (status < 200 || status >= 300) {
            throw new ServiceException("AI 服务返回异常（HTTP {}）：{}", status,
                StringUtils.abbreviate(body, ERROR_BODY_MAX_LENGTH));
        }
    }

    /**
     * 读取错误响应体（最多 1KB）
     *
     * @param body 响应流
     * @return 错误文本
     */
    private String readErrorBody(InputStream body) {
        try (InputStream inputStream = body) {
            byte[] buffer = new byte[1024];
            int read = inputStream.read(buffer);
            if (read <= 0) {
                return "";
            }
            return StringUtils.abbreviate(new String(buffer, 0, read, StandardCharsets.UTF_8),
                ERROR_BODY_MAX_LENGTH);
        } catch (IOException e) {
            return "";
        }
    }

    /**
     * 异常描述：连接被拒等场景 message 可能为 null，回退到异常类名
     *
     * @param e 异常
     * @return 可读描述
     */
    private String describe(Exception e) {
        return StringUtils.isBlank(e.getMessage()) ? e.getClass().getSimpleName() : e.getMessage();
    }

    /**
     * 解析 JSON
     *
     * @param json JSON 文本
     * @return JSON 节点
     */
    private JsonNode readTree(String json) {
        try {
            return JsonUtils.getObjectMapper().readTree(json);
        } catch (IOException e) {
            throw new ServiceException("AI 服务返回数据解析失败：{}", e.getMessage());
        }
    }

}
