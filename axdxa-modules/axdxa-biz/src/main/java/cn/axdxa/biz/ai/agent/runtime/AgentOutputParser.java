package cn.axdxa.biz.ai.agent.runtime;

import cn.axdxa.common.json.utils.JsonUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 智能体 JSON 输出解析工具（剥离 markdown 代码围栏、提取 JSON 对象、转 Map）
 *
 * @author axdxa
 * @date 2026-12-22
 */
public final class AgentOutputParser {

    /**
     * 工具类私有构造
     */
    private AgentOutputParser() {
        throw new UnsupportedOperationException("工具类不允许实例化");
    }

    /**
     * 解析模型输出为 JSON 对象节点
     *
     * @param text 模型原始输出
     * @return JSON 对象节点；无法解析时返回 null
     */
    public static JsonNode parseObject(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String cleaned = stripCodeFence(text.trim());
        ObjectMapper mapper = JsonUtils.getObjectMapper();
        JsonNode node = tryRead(mapper, cleaned);
        if (node == null) {
            // 容忍模型在 JSON 前后加了说明文字：截取第一个 { 到最后一个 }
            int start = cleaned.indexOf('{');
            int end = cleaned.lastIndexOf('}');
            if (start >= 0 && end > start) {
                node = tryRead(mapper, cleaned.substring(start, end + 1));
            }
        }
        return node != null && node.isObject() ? node : null;
    }

    /**
     * 把 JSON 对象节点转为 Map
     *
     * @param node JSON 对象节点
     * @return Map；节点为空时返回 null
     */
    public static Map<String, Object> toMap(JsonNode node) {
        if (node == null) {
            return null;
        }
        return JsonUtils.getObjectMapper().convertValue(node, new TypeReference<LinkedHashMap<String, Object>>() {
        });
    }

    /**
     * 去掉 markdown 代码围栏（如 ```json ... ```）
     *
     * @param text 原文本
     * @return 清理后的文本
     */
    private static String stripCodeFence(String text) {
        String value = text;
        if (value.startsWith("```")) {
            int firstLineEnd = value.indexOf('\n');
            if (firstLineEnd > 0) {
                value = value.substring(firstLineEnd + 1).trim();
            }
            if (value.endsWith("```")) {
                value = value.substring(0, value.length() - 3).trim();
            }
        }
        return value;
    }

    /**
     * 尝试解析 JSON（失败返回 null，不抛异常）
     *
     * @param mapper ObjectMapper
     * @param text   文本
     * @return 节点或 null
     */
    private static JsonNode tryRead(ObjectMapper mapper, String text) {
        try {
            return mapper.readTree(text);
        } catch (Exception e) {
            return null;
        }
    }
}
