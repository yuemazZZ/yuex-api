package cn.yuex.ai.mapper;

import cn.yuex.ai.domain.AiKnowledgeChunk;
import cn.yuex.ai.domain.vo.AiKnowledgeChunkVo;
import cn.yuex.common.mybatis.core.mapper.BaseMapperPlus;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * AI 知识库切片 Mapper
 *
 * @author yuex
 * @date 2026-12-04
 */
public interface AiKnowledgeChunkMapper extends BaseMapperPlus<AiKnowledgeChunk, AiKnowledgeChunkVo> {

    /**
     * 查询所有启用知识文档的切片（召回候选集）
     *
     * <p>切片表本身没有状态字段，启用状态在知识文档上，故联表过滤；一次性最多加载
     * {@code limit} 条，避免知识库无限增长后每次对话都全量扫描。</p>
     *
     * @param limit 最多加载条数
     * @return 启用的切片列表
     */
    List<AiKnowledgeChunk> selectEnabledChunks(@Param("limit") int limit);

}
