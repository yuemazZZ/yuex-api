package cn.axdxa.biz.flow.domain.bo;

import cn.axdxa.biz.flow.domain.BizFlowTask;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

/**
 * 流程任务（实例节点，承载待办/已办/审批链路）业务对象 biz_flow_task
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = BizFlowTask.class, reverseConvertGenerate = false)
public class BizFlowTaskBo extends BaseEntity {

    /**
     * 任务ID
     */
    @NotNull(message = "任务ID不能为空", groups = { EditGroup.class })
    private Long taskId;

    /**
     * 流程实例ID
     */
    @NotNull(message = "流程实例ID不能为空", groups = { AddGroup.class, EditGroup.class })
    private Long instanceId;

    /**
     * 节点ID
     */
    @NotNull(message = "节点ID不能为空", groups = { AddGroup.class, EditGroup.class })
    private Long nodeId;

    /**
     * 节点排序（冗余，按此展示链路）
     */
    private Long nodeSort;

    /**
     * 当前处理人ID
     */
    private Long assigneeId;

    /**
     * 处理人昵称（模糊筛选）
     */
    private String assigneeNickName;

    /**
     * 候选处理人ID集合（逗号分隔，或签/待认领）
     */
    private String candidateIds;

    /**
     * 原处理人ID（转办记录）
     */
    private Long originalAssigneeId;

    /**
     * 父任务ID（驳回回溯/会签子任务/转办链路）
     */
    private Long parentTaskId;

    /**
     * 状态（0待办 1已通过 2已驳回 3已转办 4已撤销 5未到达 6已跳过）
     */
    private String status;

    /**
     * 审批意见
     */
    private String commentContent;

    /**
     * 指派时间
     */
    private Date assignTime;

    /**
     * 处理时间
     */
    private Date handleTime;


}
