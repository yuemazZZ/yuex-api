package cn.axdxa.biz.ai.agent.domain.vo;

import cn.axdxa.common.core.service.ai.AiAgentInvokeResult;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 外部异步调用任务视图对象（外部公开字段）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AiAgentTaskView implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 异步任务ID（对外即 runId） */
    private String runId;

    /** 任务状态（QUEUED/RUNNING/SUCCESS/FAILED/CANCELLED） */
    private String status;

    /** 智能体编码 */
    private String agentCode;

    /** 调用方请求ID */
    private String requestId;

    /** 执行后产生的运行记录ID（biz_ai_agent_run.run_id；排队 / 取消时为空） */
    private String invokeRunId;

    /** 错误码 */
    private String errorCode;

    /** 错误信息 */
    private String errorMsg;

    /** 进入队列时间 */
    private Date queuedAt;

    /** 开始执行时间 */
    private Date startedAt;

    /** 结束时间 */
    private Date finishedAt;

    /** 结果保留到期时间 */
    private Date resultExpiresAt;

    /** 成功结果（仅 SUCCESS 返回） */
    private AiAgentInvokeResult result;
}
