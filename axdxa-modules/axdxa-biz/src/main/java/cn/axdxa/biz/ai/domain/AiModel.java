package cn.axdxa.biz.ai.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.math.BigDecimal;

/**
 * AI 模型定义对象 biz_ai_model
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_model")
public class AiModel extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 模型ID
     */
    @TableId(value = "model_id")
    private Long modelId;

    /**
     * 模型编码（对外稳定标识，创建后不可修改）
     */
    private String modelCode;

    /**
     * 模型展示名称
     */
    private String modelName;

    /**
     * 供应商ID（逻辑关联 biz_ai_provider.provider_id）
     */
    private Long providerId;

    /**
     * 供应商侧模型标识（真正发给上游的模型名/部署名）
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
     * 模型允许的最大输出 token 数（硬上限，同时作为默认 max_tokens）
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
     * 删除标志（0存在 1删除）
     */
    @TableLogic
    private String delFlag;
}
