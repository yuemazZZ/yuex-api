package cn.yuex.ai.domain;

import cn.yuex.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.math.BigDecimal;

/**
 * AI 配置对象 biz_ai_config
 *
 * <p>一个场景一行：地址、密钥、模型、提示词、采样参数、知识库召回参数都在这张表，
 * 支持同一系统里配多套（如管理端助手、散户客服各一套），场景未命中时回落到
 * {@code is_default = Y} 的默认配置。功能总开关仍在 {@code sys_config}（{@code ai.enabled}）。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_config")
public class AiConfig extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 配置ID
     */
    @TableId(value = "config_id")
    private Long configId;

    /**
     * 配置名称（管理端展示用，如「管理端智能助手」）
     */
    private String configName;

    /**
     * 使用场景（对应对话请求的 scene，同一场景只应有一条启用配置）
     */
    private String scene;

    /**
     * 服务地址（OpenAI 兼容，如 https://api.deepseek.com）
     */
    private String baseUrl;

    /**
     * 密钥（Bearer Token）
     */
    private String apiKey;

    /**
     * 模型名（如 deepseek-chat、qwen-plus）
     */
    private String model;

    /**
     * 系统提示词（为空时用内置默认提示词）
     */
    private String systemPrompt;

    /**
     * 采样温度（0~2）
     */
    private BigDecimal temperature;

    /**
     * 单次回答最大 token 数
     */
    private Integer maxTokens;

    /**
     * 带入上下文的历史轮数（1 轮 = 1 问 + 1 答）
     */
    private Integer historyRounds;

    /**
     * 调用模型超时时间（秒）
     */
    private Integer requestTimeout;

    /**
     * 知识库检索开关（Y是 N否）
     */
    private String ragEnabled;

    /**
     * 知识库召回条数
     */
    private Integer ragTopK;

    /**
     * 知识库召回最低相关度（0~1）
     */
    private BigDecimal ragMinScore;

    /**
     * 是否默认配置（Y是 N否；场景未命中时回落到默认配置）
     */
    private String isDefault;

    /**
     * 状态（0启用 1停用）
     */
    private String status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;

}
