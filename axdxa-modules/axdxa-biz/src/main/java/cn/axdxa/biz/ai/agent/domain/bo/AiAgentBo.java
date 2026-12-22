package cn.axdxa.biz.ai.agent.domain.bo;

import cn.axdxa.biz.ai.agent.domain.dto.AgentConfigDTO;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 智能体新增/修改入参（同时携带草稿配置）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 智能体ID（修改时必填） */
    @NotNull(message = "智能体ID不能为空", groups = {EditGroup.class})
    private Long agentId;

    /** 智能体编码（新增必填，创建后不可改） */
    @NotBlank(message = "智能体编码不能为空", groups = {AddGroup.class})
    @Pattern(regexp = "^[a-z][a-z0-9_]{2,63}$",
        message = "智能体编码需以小写字母开头，仅包含小写字母、数字、下划线，长度 3~64", groups = {AddGroup.class})
    private String agentCode;

    /** 智能体名称 */
    @NotBlank(message = "智能体名称不能为空", groups = {AddGroup.class, EditGroup.class})
    @Size(max = 100, message = "智能体名称长度不能超过 100", groups = {AddGroup.class, EditGroup.class})
    private String agentName;

    /** 说明 */
    @Size(max = 500, message = "说明长度不能超过 500", groups = {AddGroup.class, EditGroup.class})
    private String description;

    /** 图标 */
    @Size(max = 255, message = "图标长度不能超过 255", groups = {AddGroup.class, EditGroup.class})
    private String icon;

    /** 排序（升序） */
    private Integer sortOrder;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500", groups = {AddGroup.class, EditGroup.class})
    private String remark;

    /** 草稿配置（提示词、变量、模型、输出 schema） */
    @NotNull(message = "智能体配置不能为空", groups = {AddGroup.class, EditGroup.class})
    private AgentConfigDTO config;
}
