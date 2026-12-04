package cn.yuex.ai.domain.bo;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 会话查询条件
 *
 * <p>会话列表永远只查当前登录人自己的数据，这里只提供展示层筛选条件。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
public class AiConversationBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 会话标题（模糊匹配）
     */
    @Size(max = 100, message = "会话标题长度不能超过 100 个字符")
    private String title;

    /**
     * 使用场景（精确匹配）
     */
    @Size(max = 50, message = "使用场景长度不能超过 50 个字符")
    private String scene;

}
