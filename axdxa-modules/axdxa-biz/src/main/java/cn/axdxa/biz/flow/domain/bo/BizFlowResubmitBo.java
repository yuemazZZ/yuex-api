package cn.axdxa.biz.flow.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 重新提交流程入参（驳回至开始后，发起人复用原实例重新提交）
 *
 * @author axdxa
 */
@Data
public class BizFlowResubmitBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 业务类型
     */
    @NotBlank(message = "业务类型不能为空")
    private String businessType;

    /**
     * 业务主键ID
     */
    @NotBlank(message = "业务ID不能为空")
    private String businessId;

    /**
     * 流程标题（重新提交时可选覆盖）
     */
    @Size(max = 200, message = "流程标题长度不能超过200")
    private String title;

    /**
     * 流程变量（表单数据，重新提交时覆盖，条件表达式求值使用）
     */
    private Map<String, Object> variables;

    /**
     * 发起人ID（选填：不传则发起权归当前操作人；业务自动发起的流程重走时传原发起人）
     */
    private Long initiatorId;

}
