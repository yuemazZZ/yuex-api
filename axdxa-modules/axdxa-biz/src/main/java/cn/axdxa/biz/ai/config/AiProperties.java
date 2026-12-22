package cn.axdxa.biz.ai.config;

import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI 模型模块配置项
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Component
@ConfigurationProperties(prefix = "axdxa.ai")
public class AiProperties {

    /**
     * 凭据加密主密钥（Base64 编码的 32 字节 AES-256 密钥，建议通过环境变量 AXDXA_AI_CREDENTIAL_KEY 注入）
     */
    @ToString.Exclude
    private String credentialKey;

    /**
     * 当前凭据加密主密钥版本（默认 v1，随密文记录以便后续密钥轮换）
     */
    private String credentialKeyVersion = "v1";
}
