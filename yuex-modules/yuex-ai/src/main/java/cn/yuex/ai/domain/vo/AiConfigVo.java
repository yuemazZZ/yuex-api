package cn.yuex.ai.domain.vo;

import cn.yuex.ai.domain.AiConfig;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * AI 配置视图对象 biz_ai_config
 *
 * <p>{@code apiKey} 返回明文：该接口挂 {@code ai:config:*} 权限点，仅管理员可访问，
 * 与系统「对象存储配置」返回 secretKey 的做法一致；没有权限的角色看不到这条数据。
 * 前端表单编辑时留空表示不修改密钥。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@AutoMapper(target = AiConfig.class)
public class AiConfigVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 配置ID
     */
    private Long configId;

    /**
     * 配置名称
     */
    private String configName;

    /**
     * 使用场景
     */
    private String scene;

    /**
     * 服务地址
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
    private BigDecimal temperature;

    /**
     * 单次回答最大 token 数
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
     * 知识库检索开关（Y是 N否）
     */
    private String ragEnabled;

    /**
     * 知识库召回条数
     */
    private Integer ragTopK;

    /**
     * 知识库召回最低相关度
     */
    private BigDecimal ragMinScore;

    /**
     * 是否默认配置（Y是 N否）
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
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

}
