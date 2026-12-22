package cn.axdxa.biz.ai.agent.domain.dto;

import cn.axdxa.biz.ai.agent.enums.AiAgentCallerType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 运行时的调用来源上下文（区分后端服务 / 外部 HTTP / 管理端调试）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiAgentCallContext {

    /** 调用来源 */
    private AiAgentCallerType callerType;

    /** 外部调用方ID（仅 HTTP） */
    private Long callerId;

    /** 调用方标识 */
    private String callerName;

    /** 运行记录创建者（仅管理端调试记用户ID） */
    private Long createBy;

    /**
     * 后端服务（同 JVM）调用上下文
     *
     * @param callerName 调用方名称（可为空）
     * @return 调用上下文
     */
    public static AiAgentCallContext service(String callerName) {
        return AiAgentCallContext.builder()
            .callerType(AiAgentCallerType.SERVICE)
            .callerName(callerName)
            .build();
    }
}
