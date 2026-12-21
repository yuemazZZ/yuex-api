package cn.axdxa.biz.flow.domain.bo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 审批（同意）入参
 *
 * @author axdxa
 */
@Data
public class BizFlowApproveBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 任务ID
     */
    @NotNull(message = "任务ID不能为空")
    private Long taskId;

    /**
     * 流程实例ID（用于分布式锁）
     */
    @NotNull(message = "流程实例ID不能为空")
    private Long instanceId;

    /**
     * 审批意见
     */
    @Size(max = 1000, message = "审批意见长度不能超过1000")
    private String comment;

    /**
     * 审批后更新的流程变量（如修改金额 {amount: 800}）
     */
    private Map<String, Object> variables;

    /**
     * 审批拓展数据（审批时上传的图片/附件等）
     */
    @Valid
    private List<BizFlowTaskExtBo> taskExts;

    /**
     * 指定下一节点审批人（仅下一节点 pickAssignee = 1 时必填，且必须落在该节点配置的候选池内）
     */
    private List<Long> nextApproverIds;

}
