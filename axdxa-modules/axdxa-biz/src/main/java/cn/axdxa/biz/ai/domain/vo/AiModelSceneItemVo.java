package cn.axdxa.biz.ai.domain.vo;

import cn.axdxa.biz.ai.domain.AiModel;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 模型场景配置项视图对象（items 与 availableModels 共用结构）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@AutoMapper(target = AiModel.class)
public class AiModelSceneItemVo implements Serializable {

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
     * 所属供应商名称
     */
    private String providerName;

    /**
     * 所属供应商状态（0启用 1停用）
     */
    private String providerStatus;

    /**
     * 模型状态（0启用 1停用）
     */
    private String status;

    /**
     * 模型类型（与所属场景要求的类型一致，如 embedding 场景为 EMBEDDING）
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
     * 模型说明
     */
    private String description;

    /**
     * 排序（items 中为场景挂载排序，availableModels 中为模型自身排序）
     */
    private Integer sortOrder;

    /**
     * 是否为该场景默认模型
     */
    private Boolean isDefault;
}
