package cn.axdxa.biz.flow.domain.bo;

import cn.axdxa.biz.flow.domain.BizFlowHistory;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 流程历史业务对象 biz_flow_history
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = BizFlowHistory.class, reverseConvertGenerate = false)
public class BizFlowHistoryBo extends BaseEntity {

    /**
     * 历史ID
     */
    @NotNull(message = "历史ID不能为空", groups = { EditGroup.class })
    private Long historyId;

    /**
     * 流程实例ID
     */
    @NotNull(message = "流程实例ID不能为空", groups = { AddGroup.class, EditGroup.class })
    private Long instanceId;

    /**
     * 任务ID
     */
    private Long taskId;

    /**
     * 节点ID
     */
    private Long nodeId;

    /**
     * 节点名称（快照）
     */
    private String nodeName;

    /**
     * 操作人ID
     */
    private Long operatorId;

    /**
     * 操作人昵称（模糊筛选）
     */
    private String operatorNickName;

    /**
     * 操作类型（submit发起 approve通过 reject驳回 transfer转办 cancel撤销）
     */
    @NotBlank(message = "操作类型（submit发起 approve通过 reject驳回 transfer转办 cancel撤销）不能为空", groups = { AddGroup.class, EditGroup.class })
    private String action;

    /**
     * 来源节点ID
     */
    private Long fromNodeId;

    /**
     * 目标节点ID
     */
    private Long toNodeId;

    /**
     * 操作意见
     */
    private String commentContent;


}
