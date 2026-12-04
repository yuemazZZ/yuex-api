package cn.yuex.ai.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * AI 对话结果视图对象
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
public class AiChatVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 会话ID（新建会话时由服务端生成，前端后续提问需带回来）
     */
    private Long conversationId;

    /**
     * 本次提问的消息ID
     */
    private Long userMessageId;

    /**
     * 本次回答的消息ID
     */
    private Long assistantMessageId;

    /**
     * 回答内容（流式模式下为完整内容，前端以 delta 事件为准）
     */
    private String content;

    /**
     * 知识库引用（未启用检索或无命中时为空列表）
     */
    private List<AiReferenceVo> references;

    /**
     * token 用量（模型未返回时各项为 null）
     */
    private AiUsageVo usage;

    /**
     * 本次回答耗时（毫秒）
     */
    private Integer latencyMs;

}
