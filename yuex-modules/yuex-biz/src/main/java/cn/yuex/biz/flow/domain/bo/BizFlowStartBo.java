package cn.yuex.biz.flow.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 发起流程入参
 *
 * @author yuex
 */
@Data
public class BizFlowStartBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程标识（业务引用，如 leave/expense）
     */
    @NotBlank(message = "流程标识不能为空")
    private String flowKey;

    /**
     * 业务类型
     */
    private String businessType;

    /**
     * 业务主键ID
     */
    private String businessId;

    /**
     * 流程标题
     */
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
