package cn.axdxa.biz.flow.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.util.Date;

/**
 * 流程实例对象 biz_flow_instance
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_flow_instance")
public class BizFlowInstance extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程实例ID
     */
    @TableId(value = "instance_id")
    private Long instanceId;

    /**
     * 流程定义ID
     */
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
    private Long initiatorId;

    /**
     * 状态（0进行中 1已通过 2已驳回 3已撤销）
     */
    private String status;

    /**
     * 当前节点ID集合（逗号分隔，支持并行）
     */
    private String currentNodeIds;

    /**
     * 流程变量（JSON，条件表达式求值使用）
     */
    private String variables;

    /**
     * 发起时间
     */
    private Date startTime;

    /**
     * 结束时间
     */
    private Date endTime;

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;


}
