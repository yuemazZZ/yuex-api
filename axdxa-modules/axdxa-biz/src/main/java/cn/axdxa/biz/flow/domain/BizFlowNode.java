package cn.axdxa.biz.flow.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 流程节点对象 biz_flow_node
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_flow_node")
public class BizFlowNode extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 节点ID
     */
    @TableId(value = "node_id")
    private Long nodeId;

    /**
     * 流程定义ID
     */
    private Long definitionId;

    /**
     * 节点名称
     */
    private String nodeName;

    /**
     * 节点类型（0开始 1审批 2结束）
     */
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
     * 是否由上一审批人指定审批人（0否 1是）
     *
     * <p>为 1 时 approverType + approverConfig 不再是最终审批人，而是候选池定义，
     * 由上一节点的实际审批人从中挑选；选择结果存流程变量 pickApprover_&lt;nodeId&gt;。</p>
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

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;


}
