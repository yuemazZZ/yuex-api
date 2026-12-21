package cn.axdxa.common.encrypt.enumd;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 接口加解密算法（仅 api-decrypt 使用）
 * <p>
 * 与 {@link AlgorithmType} 区分：{@code AlgorithmType} 用于字段级数据加密（@EncryptField），
 * 本枚举只描述接口级加解密（@ApiEncrypt）支持的非对称算法。
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum ApiEncryptAlgorithm {

    /**
     * RSA：密钥与密文均为 Base64 编码
     */
    RSA("RSA", "RSA 公钥/私钥，Base64 编码"),

    /**
     * SM2：国密非对称算法，密钥与密文均为 Hex 编码（公钥/密文带 04 前缀）
     */
    SM2("SM2", "国密 SM2，Hex 编码（C1C3C2）");

    /**
     * 算法标识
     */
    private final String code;

    /**
     * 算法说明
     */
    private final String info;
}
