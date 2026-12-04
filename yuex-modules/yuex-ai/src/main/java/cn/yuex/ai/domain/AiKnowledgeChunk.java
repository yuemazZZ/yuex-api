package cn.yuex.ai.domain;

import cn.yuex.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * AI 知识库切片对象 biz_ai_knowledge_chunk
 *
 * <p>由知识库文档保存时自动重建，管理员不需要直接维护。切片表刻意不加逻辑删除字段：
 * 重建时按知识ID物理删除再批量插入，避免每次编辑都堆积 del_flag=1 的旧切片。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_knowledge_chunk")
public class AiKnowledgeChunk extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 切片ID
     */
    @TableId(value = "chunk_id")
    private Long chunkId;

    /**
     * 所属知识ID
     */
    private Long knowledgeId;

    /**
     * 切片序号（从 0 开始，用于回放原文顺序）
     */
    private Integer chunkIndex;

    /**
     * 知识标题（冗余存储，召回打分与引用展示时免联表）
     */
    private String title;

    /**
     * 知识关键词（冗余存储，参与召回打分）
     */
    private String keywords;

    /**
     * 切片内容
     */
    private String content;

    /**
     * 字符数（切片长度，用于统计）
     */
    private Integer charCount;

}
