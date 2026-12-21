package cn.axdxa.biz.flow.domain.bo;

import cn.axdxa.biz.flow.domain.BizFlowNode;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 流程节点业务对象 biz_flow_node
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = BizFlowNode.class, reverseConvertGenerate = false)
public class BizFlowNodeBo extends BaseEntity {

    /**
     * 节点ID
     */
    @NotNull(message = "节点ID不能为空", groups = { EditGroup.class })
    private Long nodeId;

    /**
     * 流程定义ID
     */
    @NotNull(message = "流程定义ID不能为空", groups = { AddGroup.class, EditGroup.class })
    private Long definitionId;

    /**
     * 节点名称
     */
    @NotBlank(message = "节点名称不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 100, message = "节点名称长度不能超过100", groups = { AddGroup.class, EditGroup.class })
    private String nodeName;

    /**
     * 节点类型（0开始 1审批 2结束）
     */
    @NotBlank(message = "节点类型（0开始 1审批 2结束）不能为空", groups = { AddGroup.class, EditGroup.class })
    private String nodeType;

    /**
     * 节点排序（决定流转顺序）
     */
    private Long nodeSort;

    /**
     * 审批人类型（user指定成员 role指定角色 expr表达式）
     */
    @Size(max = 20, message = "审批人类型长度不能超过20", groups = { AddGroup.class, EditGroup.class })
    private String approverType;

    /**
     * 审批人配置（user/role存ID集合JSON，expr存#类名.方法名(参数)表达式）
     */
    @Size(max = 1000, message = "审批人配置长度不能超过1000", groups = { AddGroup.class, EditGroup.class })
    private String approverConfig;

    /**
     * 审批方式（single单人 all会签 any或签）
     */
    @Size(max = 20, message = "审批方式长度不能超过20", groups = { AddGroup.class, EditGroup.class })
    private String approveMode;

    /**
     * 是否由上一审批人指定审批人（0否 1是；为1时审批人配置作为候选范围）
     */
    @Size(max = 1, message = "指定审批人标记长度不能超过1", groups = { AddGroup.class, EditGroup.class })
    private String pickAssignee;

    /**
     * 条件表达式（支持${}与SpringEL，发起及审批后按条件动态重建链路，不满足的节点删除，为空表示总是参与）
     */
    @Size(max = 500, message = "条件表达式长度不能超过500", groups = { AddGroup.class, EditGroup.class })
    private String conditionExpr;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注长度不能超过500", groups = { AddGroup.class, EditGroup.class })
    private String remark;


}
