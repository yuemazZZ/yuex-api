package cn.yuex.ai.service;

import cn.yuex.ai.domain.bo.AiKnowledgeBo;
import cn.yuex.ai.domain.vo.AiKnowledgeVo;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;

import java.util.Collection;

/**
 * AI 知识库服务
 *
 * @author yuex
 * @date 2026-12-04
 */
public interface IAiKnowledgeService {

    /**
     * 分页查询知识库文档
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 知识库分页列表
     */
    TableDataInfo<AiKnowledgeVo> queryPageList(AiKnowledgeBo bo, PageQuery pageQuery);

    /**
     * 查询知识库文档详情
     *
     * @param knowledgeId 知识ID
     * @return 知识库文档
     */
    AiKnowledgeVo queryById(Long knowledgeId);

    /**
     * 新增知识库文档（自动重建切片）
     *
     * @param bo 知识库文档
     * @return 是否新增成功
     */
    Boolean insertByBo(AiKnowledgeBo bo);

    /**
     * 修改知识库文档（自动重建切片）
     *
     * @param bo 知识库文档
     * @return 是否修改成功
     */
    Boolean updateByBo(AiKnowledgeBo bo);

    /**
     * 删除知识库文档（连同切片）
     *
     * @param ids 知识ID集合
     * @return 是否删除成功
     */
    Boolean deleteByIds(Collection<Long> ids);

    /**
     * 重建全部知识库文档的切片（导入演示数据、手工改过库后使用）
     *
     * @return 重建的知识文档数量
     */
    Integer rebuildAllChunks();

}
