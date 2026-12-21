package cn.axdxa.biz.flow.domain.bo;

import cn.axdxa.biz.flow.domain.BizFlowInstance;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.util.Date;

/**
 * 流程实例业务对象 biz_flow_instance
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = BizFlowInstance.class, reverseConvertGenerate = false)
public class BizFlowInstanceBo extends BaseEntity {

    /**
     * 流程实例ID
     */
    @NotNull(message = "流程实例ID不能为空", groups = { EditGroup.class })
    private Long instanceId;

    /**
     * 流程定义ID
     */
    @NotNull(message = "流程定义ID不能为空", groups = { AddGroup.class, EditGroup.class })
    private Long definitionId;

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
     * 发起人ID
     */
    @NotNull(message = "发起人ID不能为空", groups = { AddGroup.class, EditGroup.class })
    private Long initiatorId;

    /**
     * 发起人昵称（模糊筛选）
     */
    private String initiatorNickName;

    /**
     * 状态（0进行中 1已通过 2已驳回 3已撤销）
     */
    private String status;

    /**
     * 当前节点ID集合（逗号分隔，支持并行）
     */
    private String currentNodeIds;

    /**
     * 发起时间
     */
    private Date startTime;

    /**
     * 发起时间范围起（列表筛选用，作用于 start_time）
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date beginTime;

    /**
     * 发起时间范围止（列表筛选用，作用于 start_time）
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date endTime;

}
