package cn.yuex.ai.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.domain.AiKnowledge;
import cn.yuex.ai.domain.AiKnowledgeChunk;
import cn.yuex.ai.domain.bo.AiKnowledgeBo;
import cn.yuex.ai.domain.vo.AiKnowledgeVo;
import cn.yuex.ai.knowledge.KnowledgeChunker;
import cn.yuex.ai.mapper.AiKnowledgeChunkMapper;
import cn.yuex.ai.mapper.AiKnowledgeMapper;
import cn.yuex.ai.service.IAiKnowledgeService;
import cn.yuex.common.core.exception.ServiceException;
import cn.yuex.common.core.utils.MapstructUtils;
import cn.yuex.common.core.utils.StringUtils;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * AI 知识库服务实现
 *
 * <p>知识文档与切片是一对多关系：文档保存时整体重建切片（切片表无逻辑删除字段，先物理删除再插入），
 * 保证切片内容永远与正文一致。停用文档不删除切片，召回 SQL 联表按文档状态过滤。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class AiKnowledgeServiceImpl implements IAiKnowledgeService {

    private final AiKnowledgeMapper baseMapper;

    private final AiKnowledgeChunkMapper chunkMapper;

    /**
     * 分页查询知识库文档
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 知识库分页列表
     */
    @Override
    public TableDataInfo<AiKnowledgeVo> queryPageList(AiKnowledgeBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<AiKnowledge> lqw = buildQueryWrapper(bo);
        Page<AiKnowledgeVo> page = baseMapper.selectVoPage(pageQuery.build(), lqw);
        return TableDataInfo.build(page);
    }

    /**
     * 查询知识库文档详情
     *
     * @param knowledgeId 知识ID
     * @return 知识库文档
     */
    @Override
    public AiKnowledgeVo queryById(Long knowledgeId) {
        return baseMapper.selectVoById(knowledgeId);
    }

    /**
     * 新增知识库文档
     *
     * @param bo 知识库文档
     * @return 是否新增成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean insertByBo(AiKnowledgeBo bo) {
        AiKnowledge add = MapstructUtils.convert(bo, AiKnowledge.class);
        validBeforeSave(add);
        if (StringUtils.isBlank(add.getStatus())) {
            add.setStatus(AiConstants.STATUS_ENABLED);
        }
        baseMapper.insert(add);
        // 切片在主表落库后重建，需要知识ID
        rebuildChunks(add);
        bo.setKnowledgeId(add.getKnowledgeId());
        return true;
    }

    /**
     * 修改知识库文档
     *
     * @param bo 知识库文档
     * @return 是否修改成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateByBo(AiKnowledgeBo bo) {
        AiKnowledge update = MapstructUtils.convert(bo, AiKnowledge.class);
        validBeforeSave(update);
        boolean flag = baseMapper.updateById(update) > 0;
        if (flag) {
            // 管理端编辑表单会带上完整正文，直接按新正文重建切片
            rebuildChunks(update);
        }
        return flag;
    }

    /**
     * 删除知识库文档
     *
     * @param ids 知识ID集合
     * @return 是否删除成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteByIds(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            throw new ServiceException("请选择要删除的知识");
        }
        // 切片表没有逻辑删除字段，物理删干净，避免残留切片继续被召回
        chunkMapper.delete(Wrappers.lambdaQuery(AiKnowledgeChunk.class)
            .in(AiKnowledgeChunk::getKnowledgeId, ids));
        return baseMapper.deleteByIds(ids) > 0;
    }

    /**
     * 重建全部知识库文档的切片
     *
     * @return 重建的知识文档数量
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer rebuildAllChunks() {
        List<AiKnowledge> knowledgeList = baseMapper.selectList(Wrappers.lambdaQuery());
        for (AiKnowledge knowledge : knowledgeList) {
            rebuildChunks(knowledge);
        }
        log.info("AI 知识库切片重建完成，文档数={}", knowledgeList.size());
        return knowledgeList.size();
    }

    /**
     * 按正文重建某个知识文档的切片，并回写切片数量
     *
     * @param knowledge 知识文档
     */
    private void rebuildChunks(AiKnowledge knowledge) {
        Long knowledgeId = knowledge.getKnowledgeId();
        chunkMapper.delete(Wrappers.lambdaQuery(AiKnowledgeChunk.class)
            .eq(AiKnowledgeChunk::getKnowledgeId, knowledgeId));
        List<String> chunkTexts = KnowledgeChunker.split(knowledge.getContent(),
            AiConstants.CHUNK_MAX_LENGTH, AiConstants.CHUNK_MIN_LENGTH);
        List<AiKnowledgeChunk> chunks = new ArrayList<>(chunkTexts.size());
        for (int i = 0; i < chunkTexts.size(); i++) {
            String text = chunkTexts.get(i);
            AiKnowledgeChunk chunk = new AiKnowledgeChunk();
            chunk.setKnowledgeId(knowledgeId);
            chunk.setChunkIndex(i);
            chunk.setTitle(knowledge.getTitle());
            chunk.setKeywords(knowledge.getKeywords());
            chunk.setContent(text);
            chunk.setCharCount(text.length());
            chunks.add(chunk);
        }
        if (!chunks.isEmpty()) {
            chunkMapper.insertBatch(chunks);
        }
        AiKnowledge countUpdate = new AiKnowledge();
        countUpdate.setKnowledgeId(knowledgeId);
        countUpdate.setChunkCount(chunks.size());
        baseMapper.updateById(countUpdate);
        knowledge.setChunkCount(chunks.size());
    }

    /**
     * 构建查询条件
     *
     * @param bo 查询条件
     * @return 查询包装器
     */
    private LambdaQueryWrapper<AiKnowledge> buildQueryWrapper(AiKnowledgeBo bo) {
        AiKnowledgeBo query = bo == null ? new AiKnowledgeBo() : bo;
        LambdaQueryWrapper<AiKnowledge> lqw = Wrappers.lambdaQuery();
        lqw.like(StringUtils.isNotBlank(query.getTitle()), AiKnowledge::getTitle, query.getTitle());
        lqw.eq(StringUtils.isNotBlank(query.getCategory()), AiKnowledge::getCategory, query.getCategory());
        lqw.eq(StringUtils.isNotBlank(query.getStatus()), AiKnowledge::getStatus, query.getStatus());
        lqw.orderByDesc(AiKnowledge::getUpdateTime);
        return lqw;
    }

    /**
     * 保存前校验：标题唯一（同标题会重复引用、且容易让召回结果重复）
     *
     * @param knowledge 知识文档
     */
    private void validBeforeSave(AiKnowledge knowledge) {
        if (StringUtils.isBlank(knowledge.getContent())) {
            throw new ServiceException("正文不能为空");
        }
        LambdaQueryWrapper<AiKnowledge> lqw = Wrappers.lambdaQuery();
        lqw.eq(AiKnowledge::getTitle, knowledge.getTitle());
        lqw.ne(knowledge.getKnowledgeId() != null, AiKnowledge::getKnowledgeId, knowledge.getKnowledgeId());
        if (baseMapper.exists(lqw)) {
            throw new ServiceException("知识标题「{}」已存在，请勿重复录入", knowledge.getTitle());
        }
    }

}
