package cn.axdxa.biz.ai.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 模型启停状态业务对象
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiModelStatusBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 模型ID
     */
    @NotNull(message = "模型ID不能为空")
    private Long modelId;

    /**
     * 目标状态（0启用 1停用）
     */
    @NotBlank(message = "状态不能为空")
    private String status;
}
