package cn.axdxa.biz.ai.security;

import cn.axdxa.biz.ai.config.AiProperties;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.StringUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * AI 供应商凭据加解密组件（AES-256-GCM）
 *
 * <p>安全约定：</p>
 * <ul>
 *     <li>主密钥来自 {@code axdxa.ai.credential-key}，必须是 Base64 编码的 32 字节密钥；未配置或非法时拒绝加密/解密，不降级明文。</li>
 *     <li>每次加密生成 12 字节随机 nonce，使用 128 bit 认证标签，AAD 绑定 providerId（UTF-8 字节），防止密文被跨供应商挪用。</li>
 *     <li>密文封装格式为 {@code v1:<Base64(nonce || ciphertext || tag)>}，密文与主密钥均不写入日志或异常消息。</li>
 *     <li>密钥版本由 {@code credential_key_version} 字段单独记录，解密时使用当前配置的主密钥；密钥轮换后旧版本密文需先重新写入凭据。</li>
 * </ul>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Component
@RequiredArgsConstructor
public class AiCredentialCipher {

    /**
     * 密文封装格式版本前缀
     */
    private static final String ENVELOPE_PREFIX = "v1:";

    /**
     * AES-GCM 随机 nonce 长度（字节）
     */
    private static final int NONCE_LENGTH = 12;

    /**
     * AES-GCM 认证标签长度（bit）
     */
    private static final int TAG_LENGTH_BIT = 128;

    /**
     * AES-GCM 认证标签长度（字节）
     */
    private static final int TAG_LENGTH_BYTES = TAG_LENGTH_BIT / 8;

    /**
     * AES-256 主密钥长度（字节）
     */
    private static final int KEY_LENGTH_BYTES = 32;

    /**
     * 默认主密钥版本
     */
    private static final String DEFAULT_KEY_VERSION = "v1";

    /**
     * 主密钥版本最大长度（与 biz_ai_provider.credential_key_version 字段长度一致）
     */
    private static final int MAX_KEY_VERSION_LENGTH = 64;

    /**
     * 加密算法转换名
     */
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    /**
     * 密钥算法名
     */
    private static final String ALGORITHM = "AES";

    /**
     * 安全随机数生成器（线程安全，用于生成 nonce）
     */
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /**
     * AI 模块配置（提供主密钥与主密钥版本）
     */
    private final AiProperties aiProperties;

    /**
     * 加密凭据明文
     *
     * @param providerId 供应商标识（绑定为 AAD，解密时必须使用相同值）
     * @param plaintext  凭据明文
     * @return {@code v1:<Base64(nonce || ciphertext || tag)>} 格式的密文包
     */
    public String encrypt(Long providerId, String plaintext) {
        if (providerId == null) {
            throw new ServiceException("供应商ID不能为空，无法加密凭据");
        }
        if (StringUtils.isBlank(plaintext)) {
            throw new ServiceException("API Key 不能为空");
        }
        // 主密钥未配置或非法时直接拒绝，绝不降级为明文存储
        SecretKeySpec key = resolveKey();
        byte[] nonce = new byte[NONCE_LENGTH];
        SECURE_RANDOM.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BIT, nonce));
            cipher.updateAAD(buildAad(providerId));
            // doFinal 返回的字节已包含密文与 128 bit 认证标签
            byte[] cipherText = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[NONCE_LENGTH + cipherText.length];
            System.arraycopy(nonce, 0, payload, 0, NONCE_LENGTH);
            System.arraycopy(cipherText, 0, payload, NONCE_LENGTH, cipherText.length);
            return ENVELOPE_PREFIX + Base64.getEncoder().encodeToString(payload);
        } catch (GeneralSecurityException e) {
            // 不输出密钥、明文或密文内容，避免敏感信息进入日志/响应
            throw new ServiceException("AI 凭据加密失败，请检查服务端加密环境与主密钥配置");
        }
    }

    /**
     * 解密凭据密文包（使用当前配置的主密钥）
     *
     * @param providerId 供应商标识（必须与加密时一致，否则认证失败）
     * @param envelope   密文包（{@code v1:<Base64(nonce || ciphertext || tag)>}）
     * @return 凭据明文
     */
    public String decrypt(Long providerId, String envelope) {
        if (providerId == null) {
            throw new ServiceException("供应商ID不能为空，无法解密凭据");
        }
        if (StringUtils.isBlank(envelope) || !envelope.startsWith(ENVELOPE_PREFIX)) {
            throw new ServiceException("凭据密文格式非法，无法解密");
        }
        // 主密钥未配置或非法时直接拒绝，绝不返回伪明文
        SecretKeySpec key = resolveKey();
        byte[] payload;
        try {
            payload = Base64.getDecoder().decode(envelope.substring(ENVELOPE_PREFIX.length()));
        } catch (IllegalArgumentException e) {
            throw new ServiceException("凭据密文格式非法，无法解密");
        }
        // 至少需要 nonce + 认证标签 + 1 字节密文
        if (payload.length <= NONCE_LENGTH + TAG_LENGTH_BYTES) {
            throw new ServiceException("凭据密文格式非法，无法解密");
        }
        byte[] nonce = Arrays.copyOfRange(payload, 0, NONCE_LENGTH);
        byte[] cipherText = Arrays.copyOfRange(payload, NONCE_LENGTH, payload.length);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BIT, nonce));
            cipher.updateAAD(buildAad(providerId));
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (AEADBadTagException e) {
            // 认证失败可能由主密钥不匹配、AAD/providerId 不匹配或密文被篡改引起
            throw new ServiceException("凭据解密失败：主密钥与密文不匹配或密文已被篡改，请确认主密钥版本后重新写入凭据");
        } catch (GeneralSecurityException e) {
            throw new ServiceException("凭据解密失败，请检查 AI 凭据主密钥配置");
        }
    }

    /**
     * 生成凭据掩码提示（如 {@code ****abcd}；长度不超过 4 位时仅返回 {@code ****}）
     *
     * @param plaintext 凭据明文
     * @return 掩码提示，绝不返回完整明文
     */
    public String hint(String plaintext) {
        if (StringUtils.isBlank(plaintext) || plaintext.length() <= 4) {
            return "****";
        }
        return "****" + plaintext.substring(plaintext.length() - 4);
    }

    /**
     * 获取当前生效的主密钥版本（未配置时默认 v1）
     *
     * @return 主密钥版本号
     */
    public String currentKeyVersion() {
        String version = aiProperties.getCredentialKeyVersion();
        if (StringUtils.isBlank(version)) {
            return DEFAULT_KEY_VERSION;
        }
        String trimmed = version.trim();
        if (trimmed.length() > MAX_KEY_VERSION_LENGTH) {
            throw new ServiceException("AI 凭据主密钥版本配置非法：长度不能超过64");
        }
        return trimmed;
    }

    /**
     * 解析并校验主密钥
     *
     * @return AES-256 密钥
     */
    private SecretKeySpec resolveKey() {
        String configuredKey = aiProperties.getCredentialKey();
        if (StringUtils.isBlank(configuredKey)) {
            throw new ServiceException("未配置 AI 凭据主密钥（axdxa.ai.credential-key 或环境变量 AXDXA_AI_CREDENTIAL_KEY），无法保存或解密凭据");
        }
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(configuredKey.trim());
        } catch (IllegalArgumentException e) {
            // 不回显配置值，避免主密钥片段进入异常信息
            throw new ServiceException("AI 凭据主密钥配置非法：必须为 Base64 编码的 32 字节密钥");
        }
        if (keyBytes.length != KEY_LENGTH_BYTES) {
            throw new ServiceException("AI 凭据主密钥配置非法：Base64 解码后必须为 32 字节（AES-256）");
        }
        return new SecretKeySpec(keyBytes, ALGORITHM);
    }

    /**
     * 构建绑定供应商 ID 的附加认证数据（AAD）
     *
     * @param providerId 供应商ID
     * @return AAD 字节数组（providerId 的 UTF-8 字节）
     */
    private byte[] buildAad(Long providerId) {
        return String.valueOf(providerId).getBytes(StandardCharsets.UTF_8);
    }
}
