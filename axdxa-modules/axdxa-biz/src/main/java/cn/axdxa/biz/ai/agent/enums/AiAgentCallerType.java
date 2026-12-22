package cn.axdxa.biz.ai.agent.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 智能体调用来源
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Getter
@AllArgsConstructor
public enum AiAgentCallerType {

    /** 同 JVM 后端服务通过 AiAgentInvoker 调用 */
    SERVICE("SERVICE", "后端服务"),

    /** 外部系统通过 /open HTTP 接口调用 */
    HTTP("HTTP", "外部系统"),

    /** 管理端调试当前草稿 */
    ADMIN_DEBUG("ADMIN_DEBUG", "管理端调试");

    /**
     * 来源编码
     */
    private final String code;

    /**
     * 来源说明
     */
    private final String info;
}
