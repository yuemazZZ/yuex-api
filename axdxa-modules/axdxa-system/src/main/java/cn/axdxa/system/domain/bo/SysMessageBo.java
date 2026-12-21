package cn.axdxa.system.domain.bo;

import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import cn.axdxa.system.domain.SysMessage;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

/**
 * 消息通知业务对象 sys_message
 *
 * @author axdxa
 * @date 2026-09-08
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = SysMessage.class, reverseConvertGenerate = false)
public class SysMessageBo extends BaseEntity {

    /**
     * 消息ID
     */
    @NotNull(message = "消息ID不能为空", groups = { EditGroup.class })
    private Long messageId;

    /**
     * 接收人ID
     */
    @NotNull(message = "接收人ID不能为空", groups = { AddGroup.class, EditGroup.class })
    private Long receiveUserId;

    /**
     * 接收人昵称（模糊搜索用）
     */
    private String receiveNickName;

    /**
     * 消息标题
     */
    @NotBlank(message = "消息标题不能为空", groups = { AddGroup.class, EditGroup.class })
    private String title;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 消息类型（1业务 2流程）
     */
    private String messageType;

    /**
     * 业务类型（1承包商管理 2隐患排查）
     */
    private String businessType;

    /**
     * 业务ID（关联具体业务记录主键，与 biz_flow_instance.business_id 对齐）
     */
    private String businessId;

    /**
     * 流程任务ID（关联 biz_flow_task.task_id，仅流程类消息）
     */
    private Long flowTaskId;

    /**
     * PC端跳转地址
     */
    private String pcUrl;

    /**
     * APP端跳转地址
     */
    private String appUrl;

    /**
     * 是否已读（0未读 1已读）
     */
    private String readFlag;

    /**
     * 阅读时间
     */
    private Date readTime;


}
