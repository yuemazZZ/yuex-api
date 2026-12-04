package cn.yuex.ai.domain.bo;

import cn.yuex.ai.constant.AiConstants;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 对话请求对象
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
public class AiChatBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 会话ID（为空表示新建会话）
     */
    private Long conversationId;

    /**
     * 提问内容
     */
    @NotBlank(message = "提问内容不能为空")
    @Size(max = AiConstants.CONTENT_MAX_LENGTH, message = "提问内容不能超过 " + AiConstants.CONTENT_MAX_LENGTH + " 个字符")
    private String content;

    /**
     * 使用场景（为空时取会话已有场景，新建会话时按 default 处理；
     * 场景对应「AI 配置」中独立的一套配置：模型、提示词、召回参数可各不同，
     * 如 customer_service 智能客服）
     */
    @Size(max = 50, message = "使用场景长度不能超过 50 个字符")
    private String scene;

    /**
     * 是否使用知识库检索（为空时按命中配置行的 rag_enabled 处理）
     */
    private Boolean useKnowledge;

}
