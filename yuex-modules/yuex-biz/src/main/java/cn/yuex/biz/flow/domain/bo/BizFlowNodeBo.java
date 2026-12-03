package cn.yuex.biz.flow.domain.bo;

import cn.yuex.biz.flow.domain.BizFlowNode;
import cn.yuex.common.core.validate.AddGroup;
import cn.yuex.common.core.validate.EditGroup;
import cn.yuex.common.mybatis.core.domain.BaseEntity;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 流程节点业务对象 biz_flow_node
 *
 * @author yuex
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
    private String approverType;

    /**
     * 审批人配置（user/role存ID集合JSON，expr存#类名.方法名(参数)表达式）
     */
    private String approverConfig;

    /**
     * 审批方式（single单人 all会签 any或签）
     */
    private String approveMode;

    /**
     * 是否由上一审批人指定审批人（0否 1是；为1时审批人配置作为候选范围）
     */
    private String pickAssignee;

    /**
     * 条件表达式（支持${}与SpringEL，发起及审批后按条件动态重建链路，不满足的节点删除，为空表示总是参与）
     */
    private String conditionExpr;

    /**
     * 备注
     */
    private String remark;


}
