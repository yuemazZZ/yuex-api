package cn.axdxa.biz.ai.agent.support;

import cn.axdxa.biz.ai.agent.domain.dto.AgentConfigDTO;
import cn.axdxa.common.core.service.ai.AiAgentErrorCode;
import cn.axdxa.common.core.service.ai.AiAgentInvokeException;
import cn.axdxa.common.json.utils.JsonUtils;

import java.util.Map;
import java.util.regex.Matcher;

/**
 * 智能体提示词变量校验与渲染（入参视为不可信数据，仅作为用户消息内容替换）
 *
 * @author axdxa
 * @date 2026-12-22
 */
public final class AgentPromptRenderer {

    /**
     * 工具类私有构造
     */
    private AgentPromptRenderer() {
        throw new UnsupportedOperationException("工具类不允许实例化");
    }

    /**
     * 校验变量并渲染用户消息模板
     *
     * @param config    智能体配置
     * @param variables 调用方传入变量
     * @return 渲染后的用户消息
     */
    public static String renderUserPrompt(AgentConfigDTO config, Map<String, Object> variables) {
        Map<String, Object> input = variables == null ? Map.of() : variables;
        // 1. 拒绝未声明的变量，避免调用方拼错变量名却被静默忽略
        for (String key : input.keySet()) {
            boolean declared = config.getInputVariables().stream().anyMatch(v -> v.getName().equals(key));
            if (!declared) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "存在未声明的变量：" + key);
            }
        }
        // 2. 校验必填与长度，并把非字符串值按 JSON 序列化为文本
        String template = config.getUserPromptTemplate();
        Matcher matcher = AgentConfigValidator.PLACEHOLDER.matcher(template);
        StringBuffer rendered = new StringBuffer();
        while (matcher.find()) {
            String name = matcher.group(1);
            AgentConfigDTO.InputVariable variable = config.getInputVariables().stream()
                .filter(v -> v.getName().equals(name)).findFirst().orElse(null);
            Object raw = input.get(name);
            if (variable == null) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "模板使用了未声明的变量：" + name);
            }
            if (raw == null || (raw instanceof String s && s.isBlank())) {
                if (Boolean.TRUE.equals(variable.getRequired())) {
                    throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID, "缺少必填变量：" + name);
                }
                raw = "";
            }
            String text;
            if (raw instanceof String s) {
                text = s;
            } else {
                try {
                    text = JsonUtils.toJsonString(raw);
                } catch (Exception e) {
                    text = String.valueOf(raw);
                }
            }
            int maxLength = variable.getMaxLength() == null ? 4000 : variable.getMaxLength();
            if (text.length() > maxLength) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID,
                    "变量[" + name + "]长度超过上限 " + maxLength);
            }
            // quoteReplacement 防止变量值中的 $ 与 \ 被当作正则替换语法
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(text));
        }
        matcher.appendTail(rendered);
        // 3. 对未在模板中出现的可选变量无需校验（保存时已保证声明变量都会被使用）
        return rendered.toString();
    }
}
