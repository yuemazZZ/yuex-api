package cn.yuex.ai.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 功能状态视图对象
 *
 * <p>前端据此决定是否展示 AI 入口、提示「未配置密钥」等；不返回密钥本身。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
public class AiStatusVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 功能总开关是否开启（ai.enabled）
     */
    private Boolean enabled;

    /**
     * 密钥是否已配置（命中的配置行 api_key 非空）
     */
    private Boolean configured;

    /**
     * 当前模型
     */
    private String model;

    /**
     * 是否启用知识库检索
     */
    private Boolean ragEnabled;

    /**
     * 上下文历史轮数
     */
    private Integer historyRounds;

}
