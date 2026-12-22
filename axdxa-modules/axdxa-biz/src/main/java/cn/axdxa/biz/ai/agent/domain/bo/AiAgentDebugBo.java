package cn.axdxa.biz.ai.agent.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 智能体草稿调试入参
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentDebugBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 提示词变量 */
    private Map<String, Object> variables;

    /** 可选：本轮显式指定的模型编码（必须在允许列表内） */
    private String requestedModelCode;

    /** 会话编号（智能体开启会话记忆时必填，管理端调试按管理员 ID + 会话 key 隔离） */
    private String sessionKey;
}
