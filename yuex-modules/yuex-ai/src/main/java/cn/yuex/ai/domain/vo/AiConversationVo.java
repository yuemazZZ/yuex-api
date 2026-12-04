package cn.yuex.ai.domain.vo;

import cn.yuex.ai.domain.AiConversation;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * AI 会话视图对象 biz_ai_conversation
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@AutoMapper(target = AiConversation.class)
public class AiConversationVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 会话ID
     */
    private Long conversationId;

    /**
     * 使用场景
     */
    private String scene;

    /**
     * 会话标题
     */
    private String title;

    /**
     * 最近一次使用的模型
     */
    private String model;

    /**
     * 消息条数
     */
    private Integer messageCount;

    /**
     * 最后一条消息时间
     */
    private Date lastMessageTime;

    /**
     * 创建时间
     */
    private Date createTime;

}
