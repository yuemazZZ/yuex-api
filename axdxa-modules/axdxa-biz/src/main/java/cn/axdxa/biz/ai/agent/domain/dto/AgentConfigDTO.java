package cn.axdxa.biz.ai.agent.domain.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 智能体版本配置快照（序列化后保存于 biz_ai_agent_version.config_json）
 *
 * <p>只允许包含提示词、变量、模型编码与采样参数、输出 schema；禁止保存任何供应商地址、
 * 上游模型名或密钥。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AgentConfigDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 系统提示词（管理员维护，不替换变量）
     */
    private String systemPrompt;

    /**
     * 用户消息模板（支持 {{变量名}} 占位符）
     */
    private String userPromptTemplate;

    /**
     * 输入变量声明
     */
    private List<InputVariable> inputVariables = new ArrayList<>();

    /**
     * 模型与采样参数
     */
    private ModelConfig model = new ModelConfig();

    /**
     * 输出配置
     */
    private OutputConfig output = new OutputConfig();

    /**
     * 会话配置（本期仅允许 enabled=false）
     */
    private SessionConfig session = new SessionConfig();

    /**
     * 工具编码白名单（本期必须为空）
     */
    private List<String> tools = new ArrayList<>();

    /**
     * 长期记忆配置（数据库 + 关键字检索；向量检索后续接入）
     */
    private MemoryConfig memory = new MemoryConfig();

    /**
     * 输入变量声明项
     */
    @Data
    public static class InputVariable implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 变量名（模板占位符） */
        private String name;

        /** 显示名称 */
        private String label;

        /** 变量类型（本期仅 STRING） */
        private String type;

        /** 是否必填 */
        private Boolean required;

        /** 最大字符长度 */
        private Integer maxLength;
    }

    /**
     * 模型配置
     */
    @Data
    public static class ModelConfig implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 默认模型编码 */
        private String defaultModelCode;

        /** 允许调用方显式选择的模型编码列表 */
        private List<String> allowedModelCodes;

        /** 温度（NULL 用模型默认值） */
        private BigDecimal temperature;

        /** top_p（NULL 用模型默认值） */
        private BigDecimal topP;

        /** 最大输出 token（NULL 用模型默认值） */
        private Integer maxTokens;

        /** 历史轮数（预留，本期不生效） */
        private Integer contextRounds;
    }

    /**
     * 输出配置
     */
    @Data
    public static class OutputConfig implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 输出格式（TEXT / JSON） */
        private String format;

        /** JSON Schema 文本（仅 JSON 格式使用） */
        private String schema;
    }

    /**
     * 会话配置（Spring AI 2.1 Session API：数据库会话记忆 + 内建上下文压缩）
     */
    @Data
    public static class SessionConfig implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 是否开启多轮会话 */
        private Boolean enabled;

        /** 会话有效期（天；NULL 用默认 30 天） */
        private Integer ttlDays;

        /** 上下文压缩配置（启用会话时生效） */
        private CompactionConfig compaction = new CompactionConfig();
    }

    /**
     * 上下文压缩配置（映射 Spring AI Session Compaction 的 trigger / strategy）
     */
    @Data
    public static class CompactionConfig implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 是否启用上下文压缩（NULL 默认 true） */
        private Boolean enabled;

        /** 超过多少轮触发压缩（NULL 默认 20） */
        private Integer maxTurns;

        /** token 阈值比例（相对 context_window - maxOutputTokens；NULL 默认 0.7） */
        private java.math.BigDecimal tokenThresholdRatio;

        /** 压缩后保留最近多少轮（NULL 默认 10） */
        private Integer keepRecentTurns;

        /** 是否启用摘要压缩（当前仅支持 false，纯窗口策略） */
        private Boolean useSummary;

        /** 摘要模型编码（摘要压缩启用时使用；当前未开放） */
        private String summarizeModelCode;
    }

    /**
     * 长期记忆配置
     */
    @Data
    public static class MemoryConfig implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 是否启用长期记忆（模型自动获得 memory_* 工具） */
        private Boolean enabled;

        /** 写入模式（当前仅支持 TOOL：模型主动调用记忆工具） */
        private String writeMode;

        /** 检索返回条数上限（NULL 默认 5） */
        private Integer topK;

        /** 单个 scope 的记忆条数上限（NULL 默认 200） */
        private Integer maxEntries;

        /** 单条记忆正文最大字符数（NULL 默认 10000） */
        private Integer maxEntryChars;

        /** 记忆过期天数（NULL 默认 90；tools 创建时写 ttl_at） */
        private Integer ttlDays;
    }
}
