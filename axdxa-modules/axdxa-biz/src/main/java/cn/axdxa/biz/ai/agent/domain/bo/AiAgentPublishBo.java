package cn.axdxa.biz.ai.agent.domain.bo;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 智能体发布入参
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentPublishBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 变更说明 */
    @Size(max = 500, message = "变更说明长度不能超过 500")
    private String changeLog;
}
