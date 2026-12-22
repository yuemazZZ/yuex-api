package cn.axdxa.biz.ai.agent.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 外部调用方查询入参
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentCallerQueryBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 调用方名称（模糊） */
    private String callerName;

    /** 调用方编码（模糊） */
    private String callerCode;

    /** 状态 */
    private String status;
}
