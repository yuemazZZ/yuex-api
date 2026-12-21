package cn.axdxa.biz.flow.domain.vo;

import cn.axdxa.common.translation.annotation.Translation;
import cn.axdxa.common.translation.constant.TransConstant;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 审批任务信息（待办/已办列表，含节点名与实例信息）
 *
 * @author axdxa
 */
@Data
public class FlowTaskInfoVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 任务ID
     */
    private Long taskId;

    /**
     * 流程实例ID
     */
    private Long instanceId;

    /**
     * 节点ID
     */
    private Long nodeId;

    /**
     * 节点名称
     */
    private String nodeName;

    /**
     * 审批方式（single 单人 / all 会签 / any 或签），链路图上标注节点类型用
     */
    private String approveMode;

    /**
     * 节点排序
     */
    private Long nodeSort;

    /**
     * 当前处理人ID
     */
    private Long assigneeId;
    /**
     * 处理人昵称（由 assigneeId 翻译得到）
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "assigneeId")
    private String assigneeNickName;

    /**
     * 任务状态
     */
    private String status;

    /**
     * 审批意见
     */
    private String commentContent;

    /**
     * 指派时间
     */
    private Date assignTime;

    /**
     * 处理时间
     */
    private Date handleTime;

    /**
     * 流程标题
     */
    private String title;

    /**
     * 发起人ID
     */
    private Long initiatorId;
    /**
     * 发起人昵称（由 initiatorId 翻译得到）
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "initiatorId")
    private String initiatorNickName;

    /**
     * 业务类型
     */
    private String businessType;

    /**
     * 业务主键ID
     */
    private String businessId;

    /**
     * 创建时间
     */
    private Date createTime;

}
