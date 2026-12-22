package cn.axdxa.biz.ai.agent.support;

import cn.axdxa.biz.ai.agent.domain.dto.AgentConfigDTO;
import cn.axdxa.biz.ai.agent.enums.AiAgentOutputFormat;
import cn.axdxa.biz.ai.agent.runtime.AgentJsonSchemaValidator;
import cn.axdxa.biz.ai.domain.dto.AiResolvedModel;
import cn.axdxa.biz.ai.enums.AiSceneCode;
import cn.axdxa.biz.ai.service.IAiModelResolver;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.json.utils.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 智能体配置校验器（保存草稿时做结构校验，发布时追加模型可用性校验）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Component
public class AgentConfigValidator {

    /** 变量名正则 */
    public static final Pattern VARIABLE_NAME = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]{0,39}$");

    /** 模板占位符正则（只支持 {{name}} 简单占位符，不解释 SpEL / 脚本） */
    public static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\s*([a-zA-Z_][a-zA-Z0-9_]*)\\s*\\}\\}");

    /** 模型编码正则 */
    private static final Pattern MODEL_CODE = Pattern.compile("^[a-zA-Z0-9][a-zA-Z0-9_.:-]{1,63}$");

    /** 最大变量个数 */
    private static final int MAX_VARIABLES = 50;

    /** 最大允许模型个数 */
    private static final int MAX_ALLOWED_MODELS = 20;

    /** 提示词最大长度 */
    private static final int MAX_PROMPT_LENGTH = 32768;

    /** Schema 最大长度 */
    private static final int MAX_SCHEMA_LENGTH = 20000;

    /** 变量默认最大长度 */
    private static final int DEFAULT_MAX_LENGTH = 4000;

    /**
     * 保存草稿时校验并补齐默认值
     *
     * @param config 配置
     */
    public void validateForSave(AgentConfigDTO config) {
        if (config == null) {
            throw new ServiceException("智能体配置不能为空");
        }
        // 1. 提示词：系统提示词固定（不允许占位符），用户模板必须使用已声明的变量
        String systemPrompt = StringUtils.trimToNull(config.getSystemPrompt());
        if (systemPrompt == null) {
            throw new ServiceException("系统提示词不能为空");
        }
        if (systemPrompt.length() > MAX_PROMPT_LENGTH) {
            throw new ServiceException("系统提示词长度不能超过 " + MAX_PROMPT_LENGTH);
        }
        if (systemPrompt.contains("{{") || systemPrompt.contains("}}")) {
            throw new ServiceException("系统提示词不支持变量占位符，请把变量写在用户消息模板中");
        }
        config.setSystemPrompt(systemPrompt);

        String userTemplate = config.getUserPromptTemplate();
        if (userTemplate == null || userTemplate.isBlank()) {
            throw new ServiceException("用户消息模板不能为空");
        }
        if (userTemplate.length() > MAX_PROMPT_LENGTH) {
            throw new ServiceException("用户消息模板长度不能超过 " + MAX_PROMPT_LENGTH);
        }

        // 2. 变量声明
        List<AgentConfigDTO.InputVariable> variables = config.getInputVariables() == null
            ? new ArrayList<>() : config.getInputVariables();
        if (variables.size() > MAX_VARIABLES) {
            throw new ServiceException("输入变量个数不能超过 " + MAX_VARIABLES);
        }
        Set<String> declared = new LinkedHashSet<>();
        for (AgentConfigDTO.InputVariable variable : variables) {
            if (variable == null) {
                throw new ServiceException("输入变量声明不能为空");
            }
            String name = StringUtils.trimToNull(variable.getName());
            if (name == null || !VARIABLE_NAME.matcher(name).matches()) {
                throw new ServiceException("变量名不合法：" + variable.getName() + "（字母或下划线开头，仅字母数字下划线，最长 40）");
            }
            if (!declared.add(name)) {
                throw new ServiceException("变量名重复：" + name);
            }
            variable.setName(name);
            if (variable.getLabel() == null || variable.getLabel().isBlank()) {
                variable.setLabel(name);
            }
            if (StringUtils.isBlank(variable.getType())) {
                variable.setType("STRING");
            } else if (!"STRING".equalsIgnoreCase(variable.getType())) {
                throw new ServiceException("变量[" + name + "]类型只支持 STRING");
            } else {
                variable.setType("STRING");
            }
            if (variable.getRequired() == null) {
                variable.setRequired(false);
            }
            if (variable.getMaxLength() == null) {
                variable.setMaxLength(DEFAULT_MAX_LENGTH);
            }
            if (variable.getMaxLength() < 1 || variable.getMaxLength() > 100000) {
                throw new ServiceException("变量[" + name + "]最大长度必须在 1~100000 之间");
            }
        }
        config.setInputVariables(variables);

        // 3. 模板中的占位符必须与声明一致：不得使用未声明变量，也不得声明了却不用
        Set<String> used = extractPlaceholders(userTemplate);
        for (String name : used) {
            if (!declared.contains(name)) {
                throw new ServiceException("模板中使用了未声明的变量：" + name);
            }
        }
        for (String name : declared) {
            if (!used.contains(name)) {
                throw new ServiceException("变量[" + name + "]已在变量声明中但未在用户消息模板中使用");
            }
        }
        String leftover = PLACEHOLDER.matcher(userTemplate).replaceAll("");
        if (leftover.contains("{{") || leftover.contains("}}")) {
            throw new ServiceException("用户消息模板存在无法识别的占位符，仅支持 {{变量名}}");
        }

        // 4. 模型配置
        AgentConfigDTO.ModelConfig model = config.getModel() == null ? new AgentConfigDTO.ModelConfig() : config.getModel();
        String defaultModelCode = StringUtils.trimToNull(model.getDefaultModelCode());
        if (defaultModelCode == null) {
            throw new ServiceException("默认模型不能为空");
        }
        checkModelCode(defaultModelCode, "默认模型");
        model.setDefaultModelCode(defaultModelCode);
        List<String> allowed = new ArrayList<>();
        if (model.getAllowedModelCodes() != null) {
            for (String code : model.getAllowedModelCodes()) {
                String trimmed = StringUtils.trimToNull(code);
                if (trimmed == null) {
                    continue;
                }
                checkModelCode(trimmed, "允许模型");
                if (!allowed.contains(trimmed)) {
                    allowed.add(trimmed);
                }
            }
        }
        if (allowed.isEmpty()) {
            allowed.add(defaultModelCode);
        }
        if (!allowed.contains(defaultModelCode)) {
            allowed.add(0, defaultModelCode);
        }
        if (allowed.size() > MAX_ALLOWED_MODELS) {
            throw new ServiceException("允许的模型数量不能超过 " + MAX_ALLOWED_MODELS);
        }
        model.setAllowedModelCodes(allowed);
        if (model.getTemperature() != null) {
            checkRange(model.getTemperature(), BigDecimal.ZERO, new BigDecimal("2"), "温度");
        }
        if (model.getTopP() != null) {
            checkRange(model.getTopP(), BigDecimal.ZERO, BigDecimal.ONE, "topP");
        }
        if (model.getMaxTokens() != null && (model.getMaxTokens() < 1 || model.getMaxTokens() > 1000000)) {
            throw new ServiceException("最大输出 token 必须在 1~1000000 之间");
        }
        if (model.getContextRounds() != null && model.getContextRounds() < 1) {
            throw new ServiceException("上下文轮数必须为正整数");
        }
        config.setModel(model);

        // 5. 输出配置（默认 JSON）
        AgentConfigDTO.OutputConfig output = config.getOutput() == null ? new AgentConfigDTO.OutputConfig() : config.getOutput();
        String formatCode = StringUtils.isBlank(output.getFormat()) ? AiAgentOutputFormat.JSON.getCode() : output.getFormat().trim().toUpperCase();
        AiAgentOutputFormat format = AiAgentOutputFormat.ofCode(formatCode);
        if (format == null) {
            throw new ServiceException("输出格式只支持 TEXT / JSON");
        }
        output.setFormat(format.getCode());
        if (format == AiAgentOutputFormat.JSON) {
            String schemaText = StringUtils.trimToNull(output.getSchema());
            if (schemaText == null) {
                throw new ServiceException("JSON 输出必须配置 JSON Schema");
            }
            if (schemaText.length() > MAX_SCHEMA_LENGTH) {
                throw new ServiceException("JSON Schema 长度不能超过 " + MAX_SCHEMA_LENGTH);
            }
            JsonNode schemaNode;
            try {
                schemaNode = JsonUtils.getObjectMapper().readTree(schemaText);
            } catch (Exception e) {
                throw new ServiceException("JSON Schema 不是合法 JSON");
            }
            List<String> errors = AgentJsonSchemaValidator.validateSchemaDefinition(schemaNode);
            if (!errors.isEmpty()) {
                throw new ServiceException("JSON Schema 不合法：" + errors.get(0));
            }
            output.setSchema(schemaText);
        } else {
            output.setSchema(null);
        }
        config.setOutput(output);

        // 6. 会话记忆与上下文压缩（Spring AI 2.1 Session API）
        AgentConfigDTO.SessionConfig session = config.getSession() == null ? new AgentConfigDTO.SessionConfig() : config.getSession();
        if (session.getEnabled() == null) {
            session.setEnabled(false);
        }
        AgentConfigDTO.CompactionConfig compaction = session.getCompaction() == null
            ? new AgentConfigDTO.CompactionConfig() : session.getCompaction();
        if (session.getTtlDays() == null) {
            session.setTtlDays(30);
        }
        if (session.getTtlDays() < 1 || session.getTtlDays() > 365) {
            throw new ServiceException("会话有效期（天）必须在 1~365 之间");
        }
        if (compaction.getEnabled() == null) {
            compaction.setEnabled(true);
        }
        if (Boolean.TRUE.equals(compaction.getUseSummary())) {
            throw new ServiceException("当前版本暂不支持摘要压缩，compaction.useSummary 只能为 false（先使用纯窗口策略）");
        }
        if (Boolean.TRUE.equals(session.getEnabled()) && Boolean.TRUE.equals(compaction.getEnabled())) {
            if (compaction.getMaxTurns() == null) {
                compaction.setMaxTurns(20);
            }
            if (compaction.getKeepRecentTurns() == null) {
                compaction.setKeepRecentTurns(10);
            }
            if (compaction.getTokenThresholdRatio() == null) {
                compaction.setTokenThresholdRatio(new BigDecimal("0.7"));
            }
            if (compaction.getMaxTurns() < 2 || compaction.getMaxTurns() > 1000) {
                throw new ServiceException("压缩触发轮数 maxTurns 必须在 2~1000 之间");
            }
            if (compaction.getKeepRecentTurns() < 1 || compaction.getKeepRecentTurns() >= compaction.getMaxTurns()) {
                throw new ServiceException("保留最近轮数 keepRecentTurns 必须大于等于 1 且小于 maxTurns");
            }
            checkRange(compaction.getTokenThresholdRatio(), new BigDecimal("0.1"), new BigDecimal("0.95"), "token 触发比例");
        }
        session.setCompaction(compaction);
        config.setSession(session);

        // 7. 长期记忆（开启后自动注入 memory_* 工具；通用 tools 列表仍留空）
        AgentConfigDTO.MemoryConfig memory = config.getMemory() == null ? new AgentConfigDTO.MemoryConfig() : config.getMemory();
        if (memory.getEnabled() == null) {
            memory.setEnabled(false);
        }
        if (Boolean.TRUE.equals(memory.getEnabled())) {
            if (StringUtils.isBlank(memory.getWriteMode())) {
                memory.setWriteMode("TOOL");
            }
            if (!"TOOL".equalsIgnoreCase(memory.getWriteMode())) {
                throw new ServiceException("长期记忆写入模式当前只支持 TOOL（模型主动调用记忆工具）");
            }
            memory.setWriteMode("TOOL");
            if (memory.getTopK() == null) {
                memory.setTopK(5);
            }
            if (memory.getMaxEntries() == null) {
                memory.setMaxEntries(200);
            }
            if (memory.getMaxEntryChars() == null) {
                memory.setMaxEntryChars(10000);
            }
            if (memory.getTtlDays() == null) {
                memory.setTtlDays(90);
            }
            if (memory.getTopK() < 1 || memory.getTopK() > 50) {
                throw new ServiceException("长期记忆 topK 必须在 1~50 之间");
            }
            if (memory.getMaxEntries() < 1 || memory.getMaxEntries() > 2000) {
                throw new ServiceException("长期记忆 maxEntries 必须在 1~2000 之间");
            }
            if (memory.getMaxEntryChars() < 100 || memory.getMaxEntryChars() > 50000) {
                throw new ServiceException("长期记忆单条最大字符数必须在 100~50000 之间");
            }
            if (memory.getTtlDays() < 1 || memory.getTtlDays() > 3650) {
                throw new ServiceException("长期记忆 ttlDays 必须在 1~3650 之间");
            }
        }
        config.setMemory(memory);

        // 8. 通用工具调用仍为后续阶段（当前 tools 必须为空；长期记忆工具走 memory.enabled 自动注入）
        if (config.getTools() != null && !config.getTools().isEmpty()) {
            throw new ServiceException("当前版本暂不支持工具调用，tools 必须为空");
        }
        if (config.getTools() == null) {
            config.setTools(new ArrayList<>());
        }
    }

    /**
     * 发布时校验：配置结构合法 + 引用的模型在 agent 场景可用 + 参数不超过模型硬边界
     *
     * @param config   配置
     * @param resolver 统一模型解析器
     * @return 默认模型解析结果
     */
    public AiResolvedModel validateForPublish(AgentConfigDTO config, IAiModelResolver resolver) {
        validateForSave(config);
        String defaultCode = config.getModel().getDefaultModelCode();
        AiResolvedModel defaultModel;
        try {
            defaultModel = resolver.resolve(AiSceneCode.AGENT.getCode(), null, defaultCode);
        } catch (ServiceException e) {
            throw new ServiceException("默认模型不可用：" + e.getMessage());
        }
        List<AiResolvedModel> resolvedModels = new ArrayList<>();
        resolvedModels.add(defaultModel);
        for (String code : config.getModel().getAllowedModelCodes()) {
            if (code.equals(defaultCode)) {
                continue;
            }
            try {
                resolvedModels.add(resolver.resolve(AiSceneCode.AGENT.getCode(), code, null));
            } catch (ServiceException e) {
                throw new ServiceException("允许的模型[" + code + "]不可用：" + e.getMessage());
            }
        }
        Integer maxTokens = config.getModel().getMaxTokens();
        for (AiResolvedModel resolved : resolvedModels) {
            if (maxTokens != null && resolved.getMaxOutputTokens() != null && maxTokens > resolved.getMaxOutputTokens()) {
                throw new ServiceException("最大输出 token 不能超过模型[" + resolved.getModelCode() + "]的上限 " + resolved.getMaxOutputTokens());
            }
        }
        return defaultModel;
    }

    /**
     * 提取模板中的占位符变量名
     *
     * @param template 模板
     * @return 变量名集合（去重、保持顺序）
     */
    public Set<String> extractPlaceholders(String template) {
        Set<String> names = new LinkedHashSet<>();
        if (template == null) {
            return names;
        }
        Matcher matcher = PLACEHOLDER.matcher(template);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    /**
     * 校验模型编码格式
     *
     * @param code  模型编码
     * @param label 标签
     */
    private void checkModelCode(String code, String label) {
        if (!MODEL_CODE.matcher(code).matches()) {
            throw new ServiceException(label + "编码格式不合法：" + code);
        }
    }

    /**
     * 校验数值范围
     *
     * @param value 值
     * @param min   最小值
     * @param max   最大值
     * @param label 标签
     */
    private void checkRange(BigDecimal value, BigDecimal min, BigDecimal max, String label) {
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new ServiceException(label + "必须在 " + min + "~" + max + " 之间");
        }
    }
}
