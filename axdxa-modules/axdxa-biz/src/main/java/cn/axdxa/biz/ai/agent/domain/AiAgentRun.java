package cn.axdxa.biz.ai.agent.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * AI 智能体运行记录对象 biz_ai_agent_run
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@TableName("biz_ai_agent_run")
public class AiAgentRun implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 运行ID */
    @TableId(value = "run_id")
    private Long runId;

    /** 链路追踪ID */
    private String traceId;

    /** 智能体ID */
    private Long agentId;

    /** 智能体编码 */
    private String agentCode;

    /** 实际使用的版本ID */
    private Long versionId;

    /** 实际使用的版本号 */
    private Integer versionNo;

    /** 调用来源（SERVICE/HTTP/ADMIN_DEBUG） */
    private String callerType;

    /** 外部调用方ID */
    private Long callerId;

    /** 调用方标识 */
    private String callerName;

    /** 调用方请求ID */
    private String requestId;

    /** 调用方业务标识 */
    private String bizKey;

    /** 实际模型编码 */
    private String modelCode;

    /** 实际模型名称 */
    private String modelName;

    /** 供应商ID */
    private Long providerId;

    /** 上游模型名快照 */
    private String upstreamModel;

    /** 本次实际参数与开关快照 */
    private String requestParamsJson;

    /** 输入快照（仅调试保存） */
    private String inputText;

    /** 输出快照（仅调试保存） */
    private String outputText;

    /** 运行状态（RUNNING/SUCCESS/FAILED） */
    private String status;

    /** 错误码 */
    private String errorCode;

    /** 错误信息 */
    private String errorMsg;

    /** 模型结束原因 */
    private String finishReason;

    /** 输入 token 数 */
    private Integer promptTokens;

    /** 输出 token 数 */
    private Integer completionTokens;

    /** 合计 token 数 */
    private Integer totalTokens;

    /** 端到端耗时（毫秒） */
    private Integer durationMs;

    /** 开始时间 */
    private Date startTime;

    /** 结束时间 */
    private Date finishTime;

    /** 创建者（管理端调试时记用户ID） */
    private Long createBy;

    /** 记录时间 */
    private Date createTime;
}
