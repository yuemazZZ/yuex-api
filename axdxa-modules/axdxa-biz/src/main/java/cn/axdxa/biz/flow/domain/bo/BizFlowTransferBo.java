package cn.axdxa.biz.flow.domain.bo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 转办入参
 *
 * @author axdxa
 */
@Data
public class BizFlowTransferBo implements Serializable {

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
     * 转办目标用户ID
     */
    @NotNull(message = "转办人不能为空")
    private Long assigneeId;

    /**
     * 转办意见
     */
    @Size(max = 1000, message = "转办意见长度不能超过1000")
    private String comment;

    /**
     * 审批拓展数据（转办时上传的图片/附件等）
     */
    @Valid
    private List<BizFlowTaskExtBo> taskExts;

}
