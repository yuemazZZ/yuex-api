package cn.axdxa.biz.ai.domain;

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
 * AI 模型供应商接入配置对象 biz_ai_provider
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_provider")
public class AiProvider extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 供应商ID
     */
    @TableId(value = "provider_id")
    private Long providerId;

    /**
     * 供应商名称（管理端展示）
     */
    private String providerName;

    /**
     * 协议/适配器类型（如 OPENAI_COMPATIBLE）
     */
    private String protocol;

    /**
     * 接口根地址（如 https://api.deepseek.com/v1，不含具体接口路径）
     */
    private String baseUrl;

    /**
     * 凭据密文包（AES-256-GCM，包含 nonce、密文与认证标签；仅服务端读取，禁止序列化输出）
     */
    @JsonIgnore
    @ToString.Exclude
    private String credentialCiphertext;

    /**
     * 凭据掩码提示（如 ****abcd，仅管理端展示）
     */
    private String credentialHint;

    /**
     * 凭据加密主密钥版本（轮换用）
     */
    private String credentialKeyVersion;

    /**
     * 非敏感协议扩展配置（JSON 对象，禁止放入密钥）
     */
    private String configJson;

    /**
     * 状态（0启用 1停用）
     */
    private String status;

    /**
     * 显示顺序（升序）
     */
    private Integer sortOrder;

    /**
     * 备注
     */
    private String remark;

    /**
     * 删除标志（0存在 1删除）
     */
    @TableLogic
    private String delFlag;
}
