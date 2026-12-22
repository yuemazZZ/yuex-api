package cn.axdxa.biz.ai.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 供应商启停状态业务对象
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiProviderStatusBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 供应商ID
     */
    @NotNull(message = "供应商ID不能为空")
    private Long providerId;

    /**
     * 目标状态（0启用 1停用）
     */
    @NotBlank(message = "状态不能为空")
    private String status;
}
