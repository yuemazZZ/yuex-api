package cn.axdxa.biz.flow.domain.bo;

import cn.axdxa.biz.flow.domain.BizFlowDefinition;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 流程定义业务对象 biz_flow_definition
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = BizFlowDefinition.class, reverseConvertGenerate = false)
public class BizFlowDefinitionBo extends BaseEntity {

    /**
     * 流程定义ID
     */
    @NotNull(message = "流程定义ID不能为空", groups = { EditGroup.class })
    private Long definitionId;

    /**
     * 流程名称
     */
    @NotBlank(message = "流程名称不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 100, message = "流程名称长度不能超过100", groups = { AddGroup.class, EditGroup.class })
    private String flowName;

    /**
     * 流程标识（业务引用，如 leave/expense）
     */
    @NotBlank(message = "流程标识（业务引用，如 leave/expense）不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 100, message = "流程标识长度不能超过100", groups = { AddGroup.class, EditGroup.class })
    private String flowKey;

    /**
     * 状态（0启用 1停用）
     */
    private String status;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;

    /**
     * 节点列表（新增定义时同时新增；嵌套字段必须级联校验）
     */
    @Valid
    private List<BizFlowNodeBo> nodes;


}
