package cn.axdxa.biz.ai.agent.domain.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 对外 HTTP 调用请求体
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentOpenRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 提示词变量 */
    private Map<String, Object> variables;

    /** 可选：显式指定的模型编码 */
    private String requestedModelCode;

    /** 可选：调用方业务标识 */
    private String bizKey;

    /** 会话编号（开启会话记忆时必填） */
    private String sessionKey;

    /** 最终用户标识（开启会话 / 长期记忆时必填） */
    private String endUser;

    /** 最终用户类型（可选，默认 END_USER） */
    private String userType;
}
