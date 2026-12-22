package cn.axdxa.biz.ai.domain.bo;

import cn.axdxa.biz.ai.domain.AiModel;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * AI 模型定义业务对象 biz_ai_model
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@AutoMapper(target = AiModel.class, reverseConvertGenerate = false)
public class AiModelBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 模型ID（修改时必填）
     */
    @NotNull(message = "模型ID不能为空", groups = { EditGroup.class })
    private Long modelId;

    /**
     * 模型编码（新增必填，小写字母/数字/-/_，2~64 位；创建后不可修改）
     */
    @NotBlank(message = "模型编码不能为空", groups = { AddGroup.class })
    @Size(min = 2, max = 64, message = "模型编码长度必须为2~64位", groups = { AddGroup.class })
    @Pattern(regexp = "^[a-z0-9][a-z0-9_-]{1,63}$",
        message = "模型编码只能包含小写字母、数字、中划线和下划线，且需以字母或数字开头，长度2~64位", groups = { AddGroup.class })
    private String modelCode;

    /**
     * 模型展示名称
     */
    @NotBlank(message = "模型名称不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 100, message = "模型名称长度不能超过100", groups = { AddGroup.class, EditGroup.class })
    private String modelName;

    /**
     * 所属供应商ID
     */
    @NotNull(message = "所属供应商ID不能为空", groups = { AddGroup.class, EditGroup.class })
    private Long providerId;

    /**
     * 供应商侧模型标识（真正发给上游的模型名/部署名）
     */
    @NotBlank(message = "上游模型标识不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 255, message = "上游模型标识长度不能超过255", groups = { AddGroup.class, EditGroup.class })
    private String upstreamModel;

    /**
     * 模型类型（为空默认 CHAT；支持 CHAT / EMBEDDING / RERANK / IMAGE）
     */
    @Size(max = 20, message = "模型类型长度不能超过20", groups = { AddGroup.class, EditGroup.class })
    private String modelType;

    /**
     * 是否支持流式输出（为空默认 true）
     */
    private Boolean supportsStream;

    /**
     * 是否支持工具调用（为空默认 false）
     */
    private Boolean supportsTool;

    /**
     * 是否支持图片输入（为空默认 false）
     */
    private Boolean supportsVision;

    /**
     * 是否支持深度思考/推理模式（为空默认 false）
     */
    private Boolean supportsReasoning;

    /**
     * 是否支持联网搜索（为空默认 false）
     */
    private Boolean supportsWebSearch;

    /**
     * 上下文窗口上限（token，正整数）
     */
    @NotNull(message = "上下文窗口不能为空", groups = { AddGroup.class, EditGroup.class })
    @Min(value = 1, message = "上下文窗口必须为大于0的整数", groups = { AddGroup.class, EditGroup.class })
    private Integer contextWindow;

    /**
     * 模型允许的最大输出 token 数（正整数，且不能大于上下文窗口）
     */
    @NotNull(message = "最大输出 Token 数不能为空", groups = { AddGroup.class, EditGroup.class })
    @Min(value = 1, message = "最大输出 Token 数必须为大于0的整数", groups = { AddGroup.class, EditGroup.class })
    private Integer maxOutputTokens;

    /**
     * 默认温度（可空；范围 0~2，最多 2 位小数；为空表示不下发）
     */
    @DecimalMin(value = "0.00", message = "默认温度不能小于0", groups = { AddGroup.class, EditGroup.class })
    @DecimalMax(value = "2.00", message = "默认温度不能大于2", groups = { AddGroup.class, EditGroup.class })
    @Digits(integer = 1, fraction = 2, message = "默认温度最多保留2位小数", groups = { AddGroup.class, EditGroup.class })
    private BigDecimal defaultTemperature;

    /**
     * 默认 top_p（可空；范围 0~1，最多 3 位小数；为空表示不下发）
     */
    @DecimalMin(value = "0.000", message = "默认 top_p 不能小于0", groups = { AddGroup.class, EditGroup.class })
    @DecimalMax(value = "1.000", message = "默认 top_p 不能大于1", groups = { AddGroup.class, EditGroup.class })
    @Digits(integer = 1, fraction = 3, message = "默认 top_p 最多保留3位小数", groups = { AddGroup.class, EditGroup.class })
    private BigDecimal defaultTopP;

    /**
     * 默认携带历史轮数（可空；非空时为大于 0 的整数）
     */
    @Min(value = 1, message = "默认携带历史轮数必须为大于0的整数", groups = { AddGroup.class, EditGroup.class })
    private Integer defaultContextRounds;

    /**
     * 模型说明（客户端选择器可见）
     */
    @Size(max = 500, message = "模型说明长度不能超过500", groups = { AddGroup.class, EditGroup.class })
    private String description;

    /**
     * 状态（0启用 1停用；新增为空默认启用，修改为空保留原值）
     */
    private String status;

    /**
     * 显示顺序（升序，不传默认 0）
     */
    @Min(value = 0, message = "显示顺序不能小于0", groups = { AddGroup.class, EditGroup.class })
    private Integer sortOrder;
}
