package cn.yuex.ai.config;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 运行时配置快照
 *
 * <p>由 {@link AiConfigResolver} 从 {@code biz_ai_config}（AI 配置表）解析后组装；一次对话只读一次快照，
 * 避免同一轮对话里参数被改到一半导致模型、提示词不一致。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
public class AiRuntimeConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 使用场景
     */
    private String scene;

    /**
     * 服务地址（没有尾部斜杠，如 https://api.deepseek.com）
     */
    private String baseUrl;

    /**
     * 密钥
     */
    private String apiKey;

    /**
     * 模型名
     */
    private String model;

    /**
     * 系统提示词
     */
    private String systemPrompt;

    /**
     * 采样温度
     */
    private Double temperature;

    /**
     * 最大输出 token 数
     */
    private Integer maxTokens;

    /**
     * 历史轮数
     */
    private Integer historyRounds;

    /**
     * 调用超时时间（秒）
     */
    private Integer requestTimeout;

    /**
     * 是否启用知识库检索
     */
    private Boolean ragEnabled;

    /**
     * 召回条数
     */
    private Integer ragTopK;

    /**
     * 召回最低相关度
     */
    private Double ragMinScore;

}
