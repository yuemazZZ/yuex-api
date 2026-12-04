package cn.yuex.ai.domain.bo;

import cn.yuex.ai.domain.AiConfig;
import cn.yuex.common.core.validate.AddGroup;
import cn.yuex.common.core.validate.EditGroup;
import cn.yuex.common.core.validate.dicts.DictPattern;
import cn.yuex.common.mybatis.core.domain.BaseEntity;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * AI 配置业务对象 biz_ai_config
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = AiConfig.class, reverseConvertGenerate = false)
public class AiConfigBo extends BaseEntity {

    /**
     * 配置ID
     */
    @NotNull(message = "配置ID不能为空", groups = { EditGroup.class })
    private Long configId;

    /**
     * 配置名称
     */
    @NotBlank(message = "配置名称不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 100, message = "配置名称长度不能超过 100 个字符", groups = { AddGroup.class, EditGroup.class })
    private String configName;

    /**
     * 使用场景（英文字母、数字、下划线、中划线）
     */
    @NotBlank(message = "使用场景不能为空", groups = { AddGroup.class, EditGroup.class })
    @Pattern(regexp = "^[a-zA-Z0-9_-]{1,50}$",
        message = "使用场景只能由英文字母、数字、下划线、中划线组成，长度不超过 50",
        groups = { AddGroup.class, EditGroup.class })
    private String scene;

    /**
     * 服务地址（OpenAI 兼容，以 http:// 或 https:// 开头）
     */
    @NotBlank(message = "服务地址不能为空", groups = { AddGroup.class, EditGroup.class })
    @Pattern(regexp = "^https?://\\S+$", message = "服务地址必须以 http:// 或 https:// 开头",
        groups = { AddGroup.class, EditGroup.class })
    @Size(max = 200, message = "服务地址长度不能超过 200 个字符", groups = { AddGroup.class, EditGroup.class })
    private String baseUrl;

    /**
     * 密钥（Bearer Token）
     *
     * <p>编辑时留空表示不修改，避免管理端表单回显密钥；真要从有密钥改成无密钥，
     * 请直接删除该配置后重建。</p>
     */
    @Size(max = 500, message = "密钥长度不能超过 500 个字符", groups = { AddGroup.class, EditGroup.class })
    private String apiKey;

    /**
     * 模型名
     */
    @NotBlank(message = "模型名不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 100, message = "模型名长度不能超过 100 个字符", groups = { AddGroup.class, EditGroup.class })
    private String model;

    /**
     * 系统提示词
     */
    private String systemPrompt;

    /**
     * 采样温度（0~2）
     */
    @DecimalMin(value = "0", message = "采样温度不能小于 0", groups = { AddGroup.class, EditGroup.class })
    @DecimalMax(value = "2", message = "采样温度不能大于 2", groups = { AddGroup.class, EditGroup.class })
    private BigDecimal temperature;

    /**
     * 单次回答最大 token 数
     */
    @Min(value = 16, message = "最大输出 token 不能小于 16", groups = { AddGroup.class, EditGroup.class })
    @Max(value = 32768, message = "最大输出 token 不能大于 32768", groups = { AddGroup.class, EditGroup.class })
    private Integer maxTokens;

    /**
     * 历史轮数
     */
    @Min(value = 0, message = "历史轮数不能小于 0", groups = { AddGroup.class, EditGroup.class })
    @Max(value = 50, message = "历史轮数不能大于 50", groups = { AddGroup.class, EditGroup.class })
    private Integer historyRounds;

    /**
     * 调用超时时间（秒）
     */
    @Min(value = 10, message = "调用超时不能小于 10 秒", groups = { AddGroup.class, EditGroup.class })
    @Max(value = 600, message = "调用超时不能大于 600 秒", groups = { AddGroup.class, EditGroup.class })
    private Integer requestTimeout;

    /**
     * 知识库检索开关（Y是 N否）
     */
    @DictPattern(dictType = "sys_yes_no", separator = "", message = "知识库检索开关取值无效",
        groups = { AddGroup.class, EditGroup.class })
    private String ragEnabled;

    /**
     * 知识库召回条数
     */
    @Min(value = 0, message = "召回条数不能小于 0", groups = { AddGroup.class, EditGroup.class })
    @Max(value = 20, message = "召回条数不能大于 20", groups = { AddGroup.class, EditGroup.class })
    private Integer ragTopK;

    /**
     * 知识库召回最低相关度（0~1）
     */
    @DecimalMin(value = "0", message = "召回阈值不能小于 0", groups = { AddGroup.class, EditGroup.class })
    @DecimalMax(value = "1", message = "召回阈值不能大于 1", groups = { AddGroup.class, EditGroup.class })
    private BigDecimal ragMinScore;

    /**
     * 是否默认配置（Y是 N否）
     */
    @DictPattern(dictType = "sys_yes_no", separator = "", message = "是否默认取值无效",
        groups = { AddGroup.class, EditGroup.class })
    private String isDefault;

    /**
     * 状态（0启用 1停用）
     */
    @DictPattern(dictType = "sys_normal_disable", separator = "", message = "状态取值无效",
        groups = { AddGroup.class, EditGroup.class })
    private String status;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注长度不能超过 500 个字符", groups = { AddGroup.class, EditGroup.class })
    private String remark;

}
