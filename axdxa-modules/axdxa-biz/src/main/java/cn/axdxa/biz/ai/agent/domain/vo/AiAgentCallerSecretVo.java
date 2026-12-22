package cn.axdxa.biz.ai.agent.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 外部调用方密钥一次性返回对象（仅创建 / 重置密钥时返回一次）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiAgentCallerSecretVo implements Serializable {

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

    /** 签名密钥明文（仅本次返回，之后无法再查看） */
    private String appSecret;

    /** 密钥掩码提示 */
    private String secretHint;
}
