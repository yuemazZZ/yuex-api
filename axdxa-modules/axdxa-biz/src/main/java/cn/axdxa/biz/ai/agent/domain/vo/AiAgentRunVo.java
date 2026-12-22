package cn.axdxa.biz.ai.agent.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * AI 智能体运行记录视图对象
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentRunVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 运行ID */
    private Long runId;

    /** 链路追踪ID */
    private String traceId;

    /** 智能体ID */
    private Long agentId;

    /** 智能体编码 */
    private String agentCode;

    /** 版本ID */
    private Long versionId;

    /** 版本号 */
    private Integer versionNo;

    /** 调用来源 */
    private String callerType;

    /** 外部调用方ID */
    private Long callerId;

    /** 调用方标识 */
    private String callerName;

    /** 调用方请求ID */
    private String requestId;

    /** 业务标识 */
    private String bizKey;

    /** 模型编码 */
    private String modelCode;

    /** 模型名称 */
    private String modelName;

    /** 上游模型名 */
    private String upstreamModel;

    /** 请求参数快照 */
    private String requestParamsJson;

    /** 输入快照（仅 ADMIN_DEBUG 且有内容权限时返回） */
    private String inputText;

    /** 输出快照（仅 ADMIN_DEBUG 且有内容权限时返回） */
    private String outputText;

    /** 状态 */
    private String status;

    /** 错误码 */
    private String errorCode;

    /** 错误信息 */
    private String errorMsg;

    /** 结束原因 */
    private String finishReason;

    /** 输入 token 数 */
    private Integer promptTokens;

    /** 输出 token 数 */
    private Integer completionTokens;

    /** 合计 token 数 */
    private Integer totalTokens;

    /** 耗时（毫秒） */
    private Integer durationMs;

    /** 开始时间 */
    private Date startTime;

    /** 结束时间 */
    private Date finishTime;

    /** 创建者 */
    private Long createBy;

    /** 创建时间 */
    private Date createTime;
}
