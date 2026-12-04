package cn.yuex.ai.domain.vo;

import cn.yuex.ai.domain.AiKnowledgeChunk;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 知识库切片视图对象 biz_ai_knowledge_chunk
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@AutoMapper(target = AiKnowledgeChunk.class)
public class AiKnowledgeChunkVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 切片ID
     */
    private Long chunkId;

    /**
     * 所属知识ID
     */
    private Long knowledgeId;

    /**
     * 切片序号
     */
    private Integer chunkIndex;

    /**
     * 知识标题
     */
    private String title;

    /**
     * 切片内容
     */
    private String content;

    /**
     * 字符数
     */
    private Integer charCount;

}
