package cn.axdxa.biz.flow.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 流程历史对象 biz_flow_history
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_flow_history")
public class BizFlowHistory extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 历史ID
     */
    @TableId(value = "history_id")
    private Long historyId;

    /**
     * 流程实例ID
     */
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
     * 操作类型（submit发起 approve通过 reject驳回 transfer转办 cancel撤销）
     */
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

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;


}
