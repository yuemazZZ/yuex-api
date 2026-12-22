package cn.axdxa.biz.ai.agent.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 智能体外部异步调用任务状态
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Getter
@AllArgsConstructor
public enum AiAgentTaskStatus {

    /** 排队中 */
    QUEUED("QUEUED", "排队中"),

    /** 执行中 */
    RUNNING("RUNNING", "执行中"),

    /** 成功（结果保留到 resultExpiresAt） */
    SUCCESS("SUCCESS", "成功"),

    /** 失败 */
    FAILED("FAILED", "失败"),

    /** 已取消（仅排队中的任务可取消） */
    CANCELLED("CANCELLED", "已取消");

    /** 状态编码 */
    private final String code;

    /** 状态说明 */
    private final String info;
}
