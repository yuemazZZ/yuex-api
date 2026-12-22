package cn.axdxa.biz.ai.agent.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * AI 智能体外部异步调用任务对象 biz_ai_agent_task
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@TableName("biz_ai_agent_task")
public class AiAgentTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 异步任务ID（对外即 runId） */
    @TableId(value = "task_id")
    private Long taskId;

    /** 智能体ID */
    private Long agentId;

    /** 智能体编码 */
    private String agentCode;

    /** 外部调用方ID */
    private Long callerId;

    /** 调用方名称（冗余） */
    private String callerName;

    /** 调用方 X-Request-Id（幂等键） */
    private String requestId;

    /** 提交时的请求体（完成后清空） */
    private String requestJson;

    /** 任务状态（QUEUED/RUNNING/SUCCESS/FAILED/CANCELLED） */
    private String status;

    /** 执行后的运行记录ID */
    private Long runId;

    /** 成功结果快照（AiAgentInvokeResult JSON） */
    private String resultJson;

    /** 失败错误码 */
    private String errorCode;

    /** 失败信息 */
    private String errorMsg;

    /** 进入队列时间 */
    private Date queuedAt;

    /** 开始执行时间 */
    private Date startedAt;

    /** 结束时间 */
    private Date finishedAt;

    /** 结果保留到期时间 */
    private Date resultExpiresAt;

    /** 创建时间 */
    private Date createTime;

    /** 更新时间 */
    private Date updateTime;
}
