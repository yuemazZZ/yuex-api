package cn.axdxa.biz.ai.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 供应商凭据写入业务对象（只写不读，禁止记录请求日志）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiProviderCredentialBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 供应商 API Key 明文（仅用于服务端加密落库，不返回、不记录日志）
     */
    @ToString.Exclude
    @NotBlank(message = "API Key 不能为空")
    @Size(max = 4096, message = "API Key 长度不能超过4096")
    private String apiKey;
}
