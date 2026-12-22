package cn.axdxa.biz.ai.agent.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.io.Serial;

/**
 * AI 智能体外部调用方对象 biz_ai_agent_caller
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_agent_caller")
public class AiAgentCaller extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 调用方ID */
    @TableId(value = "caller_id")
    private Long callerId;

    /** 调用方编码（唯一） */
    private String callerCode;

    /** 调用方名称 */
    private String callerName;

    /** AppKey（全局唯一，请求标识） */
    private String appKey;

    /** 签名密钥密文（AES-256-GCM，禁止序列化输出） */
    @JsonIgnore
    @ToString.Exclude
    private String secretCiphertext;

    /** 密钥掩码提示 */
    private String secretHint;

    /** 可选 IP 白名单（逗号分隔） */
    private String allowedIps;

    /** 每秒请求上限（NULL 用系统默认） */
    private Integer rateLimitQps;

    /** 并发上限（NULL 用系统默认） */
    private Integer concurrencyLimit;

    /** 状态（0启用 1停用） */
    private String status;

    /** 备注 */
    private String remark;

    /** 删除标志（0存在 1删除） */
    @TableLogic
    private String delFlag;
}
