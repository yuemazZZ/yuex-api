package cn.axdxa.biz.flow.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 流程条目判定对象 biz_flow_item_decision
 *
 * <p>通用「逐条」审批记录：一行 = 某流程任务对某业务条目的一次同意 / 驳回。流程引擎本身只管
 * 实例与任务（一个任务一次「同意」推进一个节点）；需要「一个任务里对多条业务数据逐条判定」的
 * 业务（如按合并标识攒成一批的多条记录）把每条判定落在这里，再由
 * {@link cn.axdxa.biz.flow.service.FlowApproveValidator} 在「同意」前校验：本节点未判定的条目不能放行。</p>
 *
 * <p>本表只增不改（无 {@code del_flag}）：判定一旦落下就是审批留痕。重新提交会逻辑删除上一轮任务，
 * 上一轮判定仍留在表里，按 {@code task_id} 天然与新一轮隔离。</p>
 *
 * @author axdxa
 * @date 2026-10-21
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_flow_item_decision")
public class BizFlowItemDecision extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 判定记录ID
     */
    @TableId(value = "decision_id")
    private Long decisionId;

    /**
     * 流程任务ID（关联 biz_flow_task.task_id）
     */
    private Long taskId;

    /**
     * 业务条目ID（业务侧主键）
     */
    private Long itemId;

    /**
     * 审批节点ID（关联 biz_flow_node.node_id）
     */
    private Long nodeId;

    /**
     * 节点名称（快照：任务逻辑删除后仍可读）
     */
    private String nodeName;

    /**
     * 节点排序（快照，用于判定「上级节点是否已驳回」）
     */
    private Long nodeSort;

    /**
     * 是否同意（Y 同意 / N 驳回，字典 sys_yes_no）
     */
    private String agreeFlag;

    /**
     * 审批意见
     */
    private String auditRemark;

}
