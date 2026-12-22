package cn.axdxa.biz.ai.domain.vo;

import cn.axdxa.biz.ai.domain.AiModel;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * AI 模型视图对象（不包含任何凭据信息）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@AutoMapper(target = AiModel.class)
public class AiModelVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 模型ID
     */
    private Long modelId;

    /**
     * 模型编码
     */
    private String modelCode;

    /**
     * 模型展示名称
     */
    private String modelName;

    /**
     * 所属供应商ID
     */
    private Long providerId;

    /**
     * 所属供应商名称（由供应商关联补齐，仅管理端展示）
     */
    private String providerName;

    /**
     * 所属供应商状态（0启用 1停用；用于管理端禁用警告）
     */
    private String providerStatus;

    /**
     * 供应商侧模型标识
     */
    private String upstreamModel;

    /**
     * 模型类型（CHAT 对话模型 / EMBEDDING 向量模型 / RERANK 排序模型 / IMAGE 图像模型）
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
     * 默认温度（为空表示不下发）
     */
    private BigDecimal defaultTemperature;

    /**
     * 默认 top_p（为空表示不下发）
     */
    private BigDecimal defaultTopP;

    /**
     * 默认携带历史轮数（为空表示仅按上下文窗口控制）
     */
    private Integer defaultContextRounds;

    /**
     * 模型说明（客户端选择器可见）
     */
    private String description;

    /**
     * 状态（0启用 1停用）
     */
    private String status;

    /**
     * 管理列表排序（升序）
     */
    private Integer sortOrder;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;
}
