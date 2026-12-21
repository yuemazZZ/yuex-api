package cn.axdxa.system.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.util.Date;

/**
 * 消息通知对象 sys_message
 *
 * @author axdxa
 * @date 2026-09-08
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_message")
public class SysMessage extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 消息ID
     */
    @TableId(value = "message_id")
    private Long messageId;

    /**
     * 接收人ID
     */
    private Long receiveUserId;

    /**
     * 消息标题
     */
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

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;


}
