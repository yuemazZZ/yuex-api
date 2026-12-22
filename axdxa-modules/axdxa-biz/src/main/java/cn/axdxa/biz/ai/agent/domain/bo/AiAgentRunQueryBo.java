package cn.axdxa.biz.ai.agent.domain.bo;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 智能体运行记录查询入参
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentRunQueryBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 智能体ID */
    private Long agentId;

    /** 智能体编码 */
    private String agentCode;

    /** 外部调用方ID */
    private Long callerId;

    /** 调用来源（SERVICE/HTTP/ADMIN_DEBUG） */
    private String callerType;

    /** 运行状态 */
    private String status;

    /** 开始时间（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date beginTime;

    /** 结束时间（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date endTime;
}
