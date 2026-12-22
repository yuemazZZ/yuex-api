package cn.axdxa.biz.ai.domain.bo;

import cn.axdxa.biz.ai.domain.AiProvider;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 供应商业务对象 biz_ai_provider（仅基础信息，不接收任何密钥）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@AutoMapper(target = AiProvider.class, reverseConvertGenerate = false)
public class AiProviderBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 供应商ID（修改时必填）
     */
    @NotNull(message = "供应商ID不能为空", groups = { EditGroup.class })
    private Long providerId;

    /**
     * 供应商名称（管理端展示）
     */
    @NotBlank(message = "供应商名称不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 100, message = "供应商名称长度不能超过100", groups = { AddGroup.class, EditGroup.class })
    private String providerName;

    /**
     * 协议/适配器类型（P1 仅支持 OPENAI_COMPATIBLE）
     */
    @NotBlank(message = "供应商协议不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 32, message = "供应商协议长度不能超过32", groups = { AddGroup.class, EditGroup.class })
    private String protocol;

    /**
     * 接口根地址（须为 http/https 地址，不含具体接口路径）
     */
    @NotBlank(message = "接口根地址不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 500, message = "接口根地址长度不能超过500", groups = { AddGroup.class, EditGroup.class })
    private String baseUrl;

    /**
     * 非敏感协议扩展配置（JSON 对象，如 apiVersion、organization；禁止放入密钥）
     */
    private String configJson;

    /**
     * 显示顺序（升序，不传默认 0）
     */
    @Min(value = 0, message = "显示顺序不能小于0", groups = { AddGroup.class, EditGroup.class })
    private Integer sortOrder;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注长度不能超过500", groups = { AddGroup.class, EditGroup.class })
    private String remark;
}
