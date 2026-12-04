package cn.yuex.ai.domain;

import cn.yuex.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.util.Date;

/**
 * AI 会话对象 biz_ai_conversation
 *
 * <p>一个会话对应前端聊天窗口里的一条会话记录，消息明细见 {@link AiMessage}。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_conversation")
public class AiConversation extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 会话ID
     */
    @TableId(value = "conversation_id")
    private Long conversationId;

    /**
     * 所属用户ID
     */
    private Long userId;

    /**
     * 用户类型（sys_user 管理端 / app_user 用户端，用于隔离两端会话列表）
     */
    private String userType;

    /**
     * 使用场景（default / customer_service 等，决定使用哪套 AI 配置：模型、提示词、召回参数）
     */
    private String scene;

    /**
     * 会话标题（取首条提问前 30 字）
     */
    private String title;

    /**
     * 最近一次使用的模型
     */
    private String model;

    /**
     * 消息条数（用户 + 助手）
     */
    private Integer messageCount;

    /**
     * 最后一条消息时间
     */
    private Date lastMessageTime;

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;

}
