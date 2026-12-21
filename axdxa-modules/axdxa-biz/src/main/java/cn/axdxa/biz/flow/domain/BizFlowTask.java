package cn.axdxa.biz.flow.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.util.Date;

/**
 * 流程任务（实例节点，承载待办/已办/审批链路）对象 biz_flow_task
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_flow_task")
public class BizFlowTask extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 任务ID
     */
    @TableId(value = "task_id")
    private Long taskId;

    /**
     * 流程实例ID
     */
    private Long instanceId;

    /**
     * 节点ID
     */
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

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;


}
