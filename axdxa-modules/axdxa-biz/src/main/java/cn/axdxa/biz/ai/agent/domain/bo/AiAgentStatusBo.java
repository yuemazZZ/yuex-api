package cn.axdxa.biz.ai.agent.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 智能体启停入参
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentStatusBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 智能体ID */
    @NotNull(message = "智能体ID不能为空")
    private Long agentId;

    /** 目标状态（0启用 1停用） */
    @NotBlank(message = "状态不能为空")
    private String status;
}
