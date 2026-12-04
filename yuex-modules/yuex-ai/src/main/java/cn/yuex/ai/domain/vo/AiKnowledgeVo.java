package cn.yuex.ai.domain.vo;

import cn.yuex.ai.domain.AiKnowledge;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * AI 知识库文档视图对象 biz_ai_knowledge
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@AutoMapper(target = AiKnowledge.class)
public class AiKnowledgeVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 知识ID
     */
    private Long knowledgeId;

    /**
     * 标题
     */
    private String title;

    /**
     * 分类
     */
    private String category;

    /**
     * 正文
     */
    private String content;

    /**
     * 关键词
     */
    private String keywords;

    /**
     * 切片数量
     */
    private Integer chunkCount;

    /**
     * 状态（0启用 1停用）
     */
    private String status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

}
