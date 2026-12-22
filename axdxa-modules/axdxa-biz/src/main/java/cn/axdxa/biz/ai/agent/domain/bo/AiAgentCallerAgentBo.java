package cn.axdxa.biz.ai.agent.domain.bo;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 调用方授权智能体入参（整体替换）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentCallerAgentBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 调用方ID */
    @NotNull(message = "调用方ID不能为空")
    private Long callerId;

    /** 可调用智能体ID列表（空列表表示取消全部授权） */
    private List<Long> agentIds;
}
