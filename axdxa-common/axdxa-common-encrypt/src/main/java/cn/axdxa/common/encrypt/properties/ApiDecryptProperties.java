package cn.axdxa.common.encrypt.properties;

import cn.axdxa.common.encrypt.enumd.ApiEncryptAlgorithm;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * api解密属性配置类
 * @author wdhcr
 */
@Data
@ConfigurationProperties(prefix = "api-decrypt")
public class ApiDecryptProperties {

    /**
     * 加密开关
     */
    private Boolean enabled;

    /**
     * 接口加解密算法 RSA / SM2，默认 RSA
     */
    private ApiEncryptAlgorithm algorithm = ApiEncryptAlgorithm.RSA;

    /**
     * 头部标识
     */
    private String headerFlag;

    /**
     * 响应加密公钥（RSA 时使用，Base64）
     */
    private String publicKey;

    /**
     * 请求解密私钥（RSA 时使用，Base64）
     */
    private String privateKey;

    /**
     * 响应加密公钥（SM2 时使用，Hex，04 开头的未压缩点）
     */
    private String sm2PublicKey;

    /**
     * 请求解密私钥（SM2 时使用，Hex，32 字节）
     */
    private String sm2PrivateKey;

}
