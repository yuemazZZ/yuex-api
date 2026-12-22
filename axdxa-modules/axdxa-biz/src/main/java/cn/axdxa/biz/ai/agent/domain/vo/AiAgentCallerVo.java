package cn.axdxa.biz.ai.agent.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * 外部调用方视图对象（不含密钥密文与明文）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentCallerVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 调用方ID */
    private Long callerId;

    /** 调用方编码 */
    private String callerCode;

    /** 调用方名称 */
    private String callerName;

    /** AppKey */
    private String appKey;

    /** 密钥掩码提示 */
    private String secretHint;

    /** IP 白名单 */
    private String allowedIps;

    /** 每秒请求上限 */
    private Integer rateLimitQps;

    /** 并发上限 */
    private Integer concurrencyLimit;

    /** 状态 */
    private String status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private Date createTime;

    /** 更新时间 */
    private Date updateTime;

    /** 已授权智能体ID列表 */
    private List<Long> agentIds;

    /** 已授权智能体名称列表 */
    private List<String> agentNames;
}
