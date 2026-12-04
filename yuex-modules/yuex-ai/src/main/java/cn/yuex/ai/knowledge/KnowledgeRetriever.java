package cn.yuex.ai.knowledge;

import cn.yuex.ai.domain.vo.AiReferenceVo;

import java.util.List;

/**
 * 知识库检索器
 *
 * <p>当前实现为关键词召回（{@link KeywordKnowledgeRetriever}），零外部依赖、开箱可用。
 * 知识库规模变大或需要语义理解时，新增一个向量检索实现替换即可，对话服务不需要改动：
 * 只要把实现类注册为 Spring Bean 并让 {@code @Primary} 生效，或在对话服务里按配置选择。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
public interface KnowledgeRetriever {

    /**
     * 检索与提问相关的知识切片
     *
     * @param query    检索文本（当前提问 + 上一轮提问，用于处理追问）
     * @param topK     最多返回条数
     * @param minScore 最低相关度（0~1）
     * @return 按相关度降序的引用列表，无命中时返回空列表
     */
    List<AiReferenceVo> retrieve(String query, int topK, double minScore);

}
