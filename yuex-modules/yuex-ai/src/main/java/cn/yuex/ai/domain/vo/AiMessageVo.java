package cn.yuex.ai.domain.vo;

import cn.yuex.ai.domain.AiMessage;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * AI 消息视图对象 biz_ai_message
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@AutoMapper(target = AiMessage.class)
public class AiMessageVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 消息ID
     */
    private Long messageId;

    /**
     * 会话ID
     */
    private Long conversationId;

    /**
     * 角色（system / user / assistant）
     */
    private String role;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 状态（0成功 1失败）
     */
    private String status;

    /**
     * 失败原因
     */
    private String errorMsg;

    /**
     * 实际使用的模型
     */
    private String model;

    /**
     * 输入 token 数
     */
    private Integer promptTokens;

    /**
     * 输出 token 数
     */
    private Integer completionTokens;

    /**
     * 总 token 数
     */
    private Integer totalTokens;

    /**
     * 本次回答耗时（毫秒）
     */
    private Integer latencyMs;

    /**
     * 知识库引用（由 refJson 反序列化，前端可直接渲染「参考来源」）
     */
    private List<AiReferenceVo> references;

    /**
     * 创建时间
     */
    private Date createTime;

}
