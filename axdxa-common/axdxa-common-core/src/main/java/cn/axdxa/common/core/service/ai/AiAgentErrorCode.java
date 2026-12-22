package cn.axdxa.common.core.service.ai;

/**
 * 智能体调用错误码（Java 调用与对外 HTTP 调用共用，外部按 code 分支）
 *
 * @author axdxa
 * @date 2026-12-22
 */
public enum AiAgentErrorCode {

    /** 智能体不存在 */
    AGENT_NOT_FOUND,

    /** 智能体从未发布 */
    AGENT_NOT_PUBLISHED,

    /** 智能体已停用 */
    AGENT_DISABLED,

    /** 入参变量不合法 */
    AGENT_INPUT_INVALID,

    /** 显式指定的模型不在允许范围 */
    MODEL_NOT_ALLOWED,

    /** 模型 / 供应商不可用 */
    MODEL_UNAVAILABLE,

    /** 模型输出无法解析或不符合 JSON Schema */
    AGENT_OUTPUT_INVALID,

    /** 模型调用超时 */
    MODEL_TIMEOUT,

    /** 模型调用失败 */
    MODEL_CALL_FAILED,

    /** 并发闸门已满 */
    AGENT_BUSY,

    /** 其他内部错误 */
    AGENT_INTERNAL_ERROR,

    /** 外部调用认证失败 */
    AUTH_INVALID,

    /** 外部调用方无权调用该智能体 */
    CALLER_FORBIDDEN,

    /** 超过调用方 QPS 限制 */
    RATE_LIMITED,

    /** 同一 requestId 正在执行中 */
    AGENT_DUPLICATE_REQUEST,

    /** 异步任务不存在（或不属于当前调用方 / 已过期） */
    TASK_NOT_FOUND,

    /** 异步任务已开始执行或已结束，不能取消 */
    TASK_NOT_CANCELLABLE
}
