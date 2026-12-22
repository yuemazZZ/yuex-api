package cn.axdxa.biz.ai.agent.domain.dto;

import lombok.Data;

/**
 * 已通过签名校验的外部调用方上下文（仅当次请求有效）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AgentCallerContext {

    /** 调用方ID */
    private Long callerId;

    /** 调用方编码 */
    private String callerCode;

    /** 调用方名称 */
    private String callerName;

    /** AppKey */
    private String appKey;

    /** 每秒请求上限 */
    private Integer rateLimitQps;

    /** 并发上限 */
    private Integer concurrencyLimit;
}
