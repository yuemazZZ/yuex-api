package cn.axdxa.biz.flow.domain.bo;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.util.Date;

/**
 * 审批流列表查询对象（我的待办/已办/发起通用筛选）
 *
 * <p>各列表按自身口径取用：待办/已办只认 {@code title}（任务本身没有状态筛选，状态由接口固定）；
 * 我的发起额外支持 {@code status} 与发起时间范围。</p>
 *
 * @author axdxa
 * @date 2026-09-08
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class FlowQueryBo extends BaseEntity {

    /**
     * 业务类型
     */
    private String businessType;

    /**
     * 流程标题（模糊匹配流程实例标题）
     */
    private String title;

    /**
     * 流程实例状态（仅我的发起使用，见 {@code FlowInstanceStatus}）
     */
    private String status;

    /**
     * 发起时间范围起（仅我的发起使用，格式 yyyy-MM-dd HH:mm:ss）
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date beginTime;

    /**
     * 发起时间范围止（仅我的发起使用，格式 yyyy-MM-dd HH:mm:ss）
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date endTime;

}
