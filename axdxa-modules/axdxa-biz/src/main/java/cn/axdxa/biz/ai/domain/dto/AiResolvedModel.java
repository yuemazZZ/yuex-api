package cn.axdxa.biz.ai.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 统一解析后的可用模型内部 DTO（供 P2 调用层使用；不包含任何密钥或密文）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiResolvedModel implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 场景编码
     */
    private String sceneCode;

    /**
     * 模型ID
     */
    private Long modelId;

    /**
     * 模型编码（对外选择标识）
     */
    private String modelCode;

    /**
     * 模型展示名称
     */
    private String modelName;

    /**
     * 供应商ID
     */
    private Long providerId;

    /**
     * 供应商名称
     */
    private String providerName;

    /**
     * 供应商协议（适配器类型）
     */
    private String protocol;

    /**
     * 供应商接口根地址
     */
    private String baseUrl;

    /**
     * 供应商侧模型标识
     */
    private String upstreamModel;

    /**
     * 模型类型（统一解析器仅解析 CHAT 对话模型）
     */
    private String modelType;

    /**
     * 是否支持流式输出
     */
    private Boolean supportsStream;

    /**
     * 是否支持工具调用
     */
    private Boolean supportsTool;

    /**
     * 是否支持图片输入
     */
    private Boolean supportsVision;

    /**
     * 是否支持深度思考/推理模式
     */
    private Boolean supportsReasoning;

    /**
     * 是否支持联网搜索
     */
    private Boolean supportsWebSearch;

    /**
     * 上下文窗口上限（token）
     */
    private Integer contextWindow;

    /**
     * 模型允许的最大输出 token 数
     */
    private Integer maxOutputTokens;

    /**
     * 默认温度（NULL 表示不下发）
     */
    private BigDecimal defaultTemperature;

    /**
     * 默认 top_p（NULL 表示不下发）
     */
    private BigDecimal defaultTopP;

    /**
     * 默认携带历史轮数（NULL 表示仅按 context_window 控制）
     */
    private Integer defaultContextRounds;
}
