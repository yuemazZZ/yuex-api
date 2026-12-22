package cn.axdxa.biz.ai.domain.vo;

import cn.axdxa.biz.ai.domain.AiModel;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 客户端模型选项视图对象（白名单字段：不暴露 ID、供应商、上游模型、地址、凭据与默认采样参数）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@AutoMapper(target = AiModel.class)
public class AiModelOptionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 模型编码（客户端选择模型使用的稳定标识）
     */
    private String modelCode;

    /**
     * 模型展示名称
     */
    private String modelName;

    /**
     * 模型说明
     */
    private String description;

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
     * 是否为该场景默认模型
     */
    private Boolean isDefault;
}
