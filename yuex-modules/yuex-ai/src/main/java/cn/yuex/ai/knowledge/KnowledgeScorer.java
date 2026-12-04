package cn.yuex.ai.knowledge;

import cn.yuex.ai.domain.AiKnowledgeChunk;
import cn.yuex.ai.domain.vo.AiReferenceVo;
import cn.yuex.common.core.utils.StringUtils;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 知识库关键词召回打分器（纯逻辑，无 IO，便于单测）
 *
 * <p>打分方式为「IDF 加权的词覆盖率」：</p>
 * <ol>
 *     <li>把提问与每个切片（标题 + 关键词 + 正文）都切成词项；</li>
 *     <li>统计每个提问词在候选切片中的文档频率 df，算 IDF（越罕见的词权重越高，
 *         「怎么」「可以」这类高频疑问词权重接近 0）；</li>
 *     <li>切片得分 =（命中的提问词权重 / 候选集里出现过的提问词权重）× 提问词覆盖率；
 *         覆盖率 = 知识库出现过的提问词数 / 提问词总数，用来惩罚「只蹭到一个词」的误召回；</li>
 *     <li>低于阈值丢弃，按得分降序取前 topK 条；提问词在知识库里一个都没出现时直接不召回。</li>
 * </ol>
 *
 * <p>相比 BM25，覆盖率语义更容易解释阈值：0.25 约等于「提问词有四分之一以上在知识库出现过，
 * 且命中的切片把这些词基本覆盖全」。知识库规模超过几千条切片时应换成向量检索，
 * 接口见 {@link KnowledgeRetriever}。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class KnowledgeScorer {

    /**
     * 打分
     *
     * @param query   提问文本
     * @param chunks  候选切片
     * @param topK    最多返回条数
     * @param minScore 最低相关度（0~1）
     * @return 按相关度降序的引用列表
     */
    public static List<AiReferenceVo> score(String query, List<AiKnowledgeChunk> chunks,
                                            int topK, double minScore) {
        List<AiReferenceVo> references = new ArrayList<>();
        if (StringUtils.isBlank(query) || chunks == null || chunks.isEmpty() || topK <= 0) {
            return references;
        }
        Set<String> queryTerms = ChineseTextTokenizer.tokenize(query);
        if (queryTerms.isEmpty()) {
            return references;
        }
        int chunkCount = chunks.size();
        List<Set<String>> chunkTerms = new ArrayList<>(chunkCount);
        Map<String, Integer> documentFrequency = new HashMap<>();
        // 1、一次性算出每个切片的词集合与提问词的文档频率
        for (AiKnowledgeChunk chunk : chunks) {
            Set<String> terms = new HashSet<>();
            terms.addAll(ChineseTextTokenizer.tokenize(chunk.getTitle()));
            terms.addAll(ChineseTextTokenizer.tokenize(chunk.getKeywords()));
            terms.addAll(ChineseTextTokenizer.tokenize(chunk.getContent()));
            chunkTerms.add(terms);
            for (String term : queryTerms) {
                if (terms.contains(term)) {
                    documentFrequency.merge(term, 1, Integer::sum);
                }
            }
        }
        // 2、IDF 权重：df 越小权重越大。只看候选集里出现过的词项——
        //    中文二元组会切出「码忘」「了怎」这类跨词边界的碎片，它们在知识库里必然不存在，
        //    若计入分母会把真正命中的词权重稀释掉，导致明明相关却低于阈值。
        Map<String, Double> weights = new HashMap<>();
        double totalWeight = 0D;
        for (String term : queryTerms) {
            int df = documentFrequency.getOrDefault(term, 0);
            if (df <= 0) {
                continue;
            }
            double idf = Math.log(1D + (chunkCount - df + 0.5D) / (df + 0.5D));
            weights.put(term, idf);
            totalWeight += idf;
        }
        if (weights.isEmpty() || totalWeight <= 0D) {
            // 提问词在知识库里一个都没出现：说明知识库没覆盖这个问题，不硬凑引用
            return references;
        }
        // 提问词覆盖率：知识库里没出现的词要扣分，否则「发票开具流程」只命中一个「流程」
        // 也能拿满分，误召回审批流程文档
        double termCoverage = (double) weights.size() / queryTerms.size();
        // 3、切片得分 = 命中词权重占比 × 提问词覆盖率
        for (int i = 0; i < chunkCount; i++) {
            double hitWeight = 0D;
            for (String term : weights.keySet()) {
                if (chunkTerms.get(i).contains(term)) {
                    hitWeight += weights.get(term);
                }
            }
            double score = (hitWeight / totalWeight) * termCoverage;
            if (score < minScore) {
                continue;
            }
            AiKnowledgeChunk chunk = chunks.get(i);
            AiReferenceVo reference = new AiReferenceVo();
            reference.setKnowledgeId(chunk.getKnowledgeId());
            reference.setTitle(chunk.getTitle());
            reference.setContent(chunk.getContent());
            // 保留两位小数，前端展示与日志排查都方便
            reference.setScore(Math.round(score * 100D) / 100D);
            references.add(reference);
        }
        references.sort(Comparator.comparing(AiReferenceVo::getScore).reversed());
        if (references.size() > topK) {
            return new ArrayList<>(references.subList(0, topK));
        }
        return references;
    }

}
