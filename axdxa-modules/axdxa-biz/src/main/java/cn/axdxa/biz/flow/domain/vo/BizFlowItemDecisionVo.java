package cn.axdxa.biz.flow.domain.vo;

import cn.axdxa.biz.flow.domain.BizFlowItemDecision;
import cn.axdxa.common.translation.annotation.Translation;
import cn.axdxa.common.translation.constant.TransConstant;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 流程条目判定视图对象 biz_flow_item_decision
 *
 * @author axdxa
 * @date 2026-10-21
 */
@Data
@AutoMapper(target = BizFlowItemDecision.class)
public class BizFlowItemDecisionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 判定记录ID
     */
    private Long decisionId;

    /**
     * 流程任务ID
     */
    private Long taskId;

    /**
     * 业务条目ID
     */
    private Long itemId;

    /**
     * 审批节点ID
     */
    private Long nodeId;

    /**
     * 节点名称（快照）
     */
    private String nodeName;

    /**
     * 节点排序（快照）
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

    /**
     * 判定人（审计字段 create_by）
     */
    private Long createBy;

    /**
     * 判定人昵称
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "createBy")
    private String createByNickName;

    /**
     * 判定时间（审计字段 create_time）
     */
    private Date createTime;

}
