package cn.yuex.ai.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 知识库引用视图对象
 *
 * <p>一次回答可能命中多个切片，前端可展示「参考来源」，方便用户判断答案可信度。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
public class AiReferenceVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 命中的知识文档ID
     */
    private Long knowledgeId;

    /**
     * 知识标题
     */
    private String title;

    /**
     * 命中的切片内容
     */
    private String content;

    /**
     * 相关度（0~1，越大越相关）
     */
    private Double score;

}
