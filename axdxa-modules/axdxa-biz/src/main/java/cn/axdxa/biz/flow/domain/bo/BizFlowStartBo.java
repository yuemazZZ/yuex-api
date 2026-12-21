package cn.axdxa.biz.flow.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 发起流程入参
 *
 * @author axdxa
 */
@Data
public class BizFlowStartBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程标识（业务引用，如 leave/expense）
     */
    @NotBlank(message = "流程标识不能为空")
    @Size(max = 100, message = "流程标识长度不能超过100")
    private String flowKey;

    /**
     * 业务类型（与业务主键共同构成流程实例唯一键，必填）
     */
    @NotBlank(message = "业务类型不能为空")
    @Size(max = 50, message = "业务类型长度不能超过50")
    private String businessType;

    /**
     * 业务主键ID（与业务类型共同构成流程实例唯一键，必填）
     */
    @NotBlank(message = "业务ID不能为空")
    @Size(max = 64, message = "业务ID长度不能超过64")
    private String businessId;

    /**
     * 流程标题
     */
    @Size(max = 200, message = "流程标题长度不能超过200")
    private String title;

    /**
     * 流程变量（表单数据，条件表达式求值使用，如 {amount: 2000}）
     */
    private Map<String, Object> variables;

    /**
     * 发起人ID（仅服务端内部指定：业务自动发起的流程以业务侧指定人为发起人）
     *
     * <p>为空时取当前登录用户；对外的发起接口会清空该值，客户端传了也不生效。</p>
     */
    private Long initiatorId;

}
