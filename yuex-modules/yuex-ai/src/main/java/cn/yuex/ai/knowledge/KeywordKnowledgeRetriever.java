package cn.yuex.ai.knowledge;

import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.domain.AiKnowledgeChunk;
import cn.yuex.ai.domain.vo.AiReferenceVo;
import cn.yuex.ai.mapper.AiKnowledgeChunkMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 关键词知识库检索器
 *
 * <p>每次对话从启用状态的切片中加载最多 {@link AiConstants#CHUNK_SCAN_MAX} 条候选，
 * 交给 {@link KnowledgeScorer} 打分。知识库规模较大时全量加载会变慢，届时改用向量检索
 * （见 docs/ai-module-2026-12-04.md 的扩展方向）。</p>
 *
 * <p>检索失败不阻断对话：记录错误日志后返回空列表，本轮回答退化为不使用知识库。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeywordKnowledgeRetriever implements KnowledgeRetriever {

    private final AiKnowledgeChunkMapper chunkMapper;

    /**
     * 检索与提问相关的知识切片
     *
     * @param query    检索文本
     * @param topK     最多返回条数
     * @param minScore 最低相关度
     * @return 引用列表
     */
    @Override
    public List<AiReferenceVo> retrieve(String query, int topK, double minScore) {
        try {
            List<AiKnowledgeChunk> chunks = chunkMapper.selectEnabledChunks(AiConstants.CHUNK_SCAN_MAX);
            if (chunks == null || chunks.isEmpty()) {
                return new ArrayList<>();
            }
            return KnowledgeScorer.score(query, chunks, topK, minScore);
        } catch (Exception e) {
            // 知识库只是增强项，检索异常不应该让用户问不了问题
            log.error("知识库召回失败，本轮回答不使用知识库", e);
            return new ArrayList<>();
        }
    }

}
