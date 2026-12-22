package cn.axdxa.biz.ai.agent.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 智能体运行状态
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Getter
@AllArgsConstructor
public enum AiAgentRunStatus {

    /** 执行中 */
    RUNNING("RUNNING", "执行中"),

    /** 成功 */
    SUCCESS("SUCCESS", "成功"),

    /** 失败 */
    FAILED("FAILED", "失败");

    /**
     * 状态编码
     */
    private final String code;

    /**
     * 状态说明
     */
    private final String info;
}
