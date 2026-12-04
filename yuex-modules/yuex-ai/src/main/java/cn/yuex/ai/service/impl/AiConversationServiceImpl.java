package cn.yuex.ai.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.domain.AiConversation;
import cn.yuex.ai.domain.AiMessage;
import cn.yuex.ai.domain.bo.AiConversationBo;
import cn.yuex.ai.domain.vo.AiConversationVo;
import cn.yuex.ai.domain.vo.AiMessageVo;
import cn.yuex.ai.domain.vo.AiReferenceVo;
import cn.yuex.ai.enums.AiMessageStatus;
import cn.yuex.ai.mapper.AiConversationMapper;
import cn.yuex.ai.mapper.AiMessageMapper;
import cn.yuex.ai.service.IAiConversationService;
import cn.yuex.common.core.exception.ServiceException;
import cn.yuex.common.core.utils.MapstructUtils;
import cn.yuex.common.core.utils.StringUtils;
import cn.yuex.common.json.utils.JsonUtils;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * AI 会话服务实现
 *
 * @author yuex
 * @date 2026-12-04
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class AiConversationServiceImpl implements IAiConversationService {

    private final AiConversationMapper conversationMapper;

    private final AiMessageMapper messageMapper;

    /**
     * 新建会话
     *
     * @param userId       所属用户ID
     * @param userType     用户类型
     * @param scene        使用场景
     * @param firstContent 首条提问
     * @return 新会话
     */
    @Override
    public AiConversation createConversation(Long userId, String userType, String scene, String firstContent) {
        AiConversation conversation = new AiConversation();
        conversation.setUserId(userId);
        conversation.setUserType(userType);
        conversation.setScene(scene);
        conversation.setTitle(buildTitle(firstContent));
        conversation.setMessageCount(0);
        // 流式对话在独立线程执行，没有 Sa-Token 上下文，自动填充会落到 -1，这里显式写真实用户
        conversation.setCreateBy(userId);
        conversation.setUpdateBy(userId);
        conversationMapper.insert(conversation);
        return conversation;
    }

    /**
     * 查询会话并校验归属
     *
     * @param conversationId 会话ID
     * @param userId         当前用户ID
     * @return 会话
     */
    @Override
    public AiConversation getOwnedConversation(Long conversationId, Long userId) {
        if (conversationId == null) {
            throw new ServiceException("会话ID不能为空");
        }
        AiConversation conversation = conversationMapper.selectById(conversationId);
        if (conversation == null) {
            throw new ServiceException("会话不存在或已删除");
        }
        // 会话列表按用户隔离：即使拿到别人的会话ID也不能读、不能续聊
        if (!conversation.getUserId().equals(userId)) {
            throw new ServiceException("无权访问该会话");
        }
        return conversation;
    }

    /**
     * 加载最近若干轮消息
     *
     * @param conversationId 会话ID
     * @param rounds         轮数
     * @return 消息列表（正序）
     */
    @Override
    public List<AiMessage> loadRecentMessages(Long conversationId, int rounds) {
        List<AiMessage> messages = new ArrayList<>();
        if (conversationId == null || rounds <= 0) {
            return messages;
        }
        Page<AiMessage> page = new Page<>(1, rounds * 2L);
        page.setSearchCount(false);
        LambdaQueryWrapper<AiMessage> lqw = Wrappers.lambdaQuery();
        lqw.eq(AiMessage::getConversationId, conversationId);
        // 失败消息（部分内容 / 报错）不进入上下文，避免模型照着半截话继续编
        lqw.eq(AiMessage::getStatus, AiMessageStatus.SUCCESS.getCode());
        lqw.orderByDesc(AiMessage::getCreateTime).orderByDesc(AiMessage::getMessageId);
        List<AiMessage> records = messageMapper.selectPage(page, lqw).getRecords();
        messages.addAll(records);
        Collections.reverse(messages);
        return messages;
    }

    /**
     * 分页查询当前用户的会话列表
     *
     * @param userId    当前用户ID
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 会话分页列表
     */
    @Override
    public TableDataInfo<AiConversationVo> queryMyPageList(Long userId, AiConversationBo bo, PageQuery pageQuery) {
        AiConversationBo query = bo == null ? new AiConversationBo() : bo;
        LambdaQueryWrapper<AiConversation> lqw = Wrappers.lambdaQuery();
        lqw.eq(AiConversation::getUserId, userId);
        lqw.like(StringUtils.isNotBlank(query.getTitle()), AiConversation::getTitle, query.getTitle());
        lqw.eq(StringUtils.isNotBlank(query.getScene()), AiConversation::getScene, query.getScene());
        lqw.orderByDesc(AiConversation::getLastMessageTime);
        lqw.orderByDesc(AiConversation::getCreateTime);
        Page<AiConversationVo> page = conversationMapper.selectVoPage(pageQuery.build(), lqw);
        return TableDataInfo.build(page);
    }

    /**
     * 查询会话消息
     *
     * @param conversationId 会话ID
     * @param userId         当前用户ID
     * @param limit          最多返回条数
     * @return 消息列表（正序）
     */
    @Override
    public List<AiMessageVo> queryMessages(Long conversationId, Long userId, Integer limit) {
        getOwnedConversation(conversationId, userId);
        int size = limit == null ? AiConstants.MESSAGE_QUERY_DEFAULT
            : Math.min(Math.max(limit, 1), AiConstants.MESSAGE_QUERY_MAX);
        Page<AiMessage> page = new Page<>(1, size);
        page.setSearchCount(false);
        LambdaQueryWrapper<AiMessage> lqw = Wrappers.lambdaQuery();
        lqw.eq(AiMessage::getConversationId, conversationId);
        lqw.orderByDesc(AiMessage::getCreateTime).orderByDesc(AiMessage::getMessageId);
        List<AiMessage> records = messageMapper.selectPage(page, lqw).getRecords();
        List<AiMessageVo> list = new ArrayList<>(records.size());
        // 倒序查出最近 N 条后反转成正序，前端从上往下渲染
        for (int i = records.size() - 1; i >= 0; i--) {
            AiMessage message = records.get(i);
            AiMessageVo vo = MapstructUtils.convert(message, AiMessageVo.class);
            if (vo == null) {
                continue;
            }
            vo.setReferences(parseReferences(message.getRefJson()));
            list.add(vo);
        }
        return list;
    }

    /**
     * 删除当前用户自己的会话
     *
     * @param userId 当前用户ID
     * @param ids    会话ID集合
     * @return 是否删除成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteMyConversations(Long userId, Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            throw new ServiceException("请选择要删除的会话");
        }
        List<Long> conversationIds = new ArrayList<>(ids.size());
        // 去空，避免前端传入 [null] 时 selectList 报错
        for (Long id : ids) {
            if (id != null) {
                conversationIds.add(id);
            }
        }
        if (conversationIds.isEmpty()) {
            throw new ServiceException("请选择要删除的会话");
        }
        LambdaQueryWrapper<AiConversation> lqw = Wrappers.lambdaQuery();
        lqw.in(AiConversation::getConversationId, conversationIds);
        lqw.eq(AiConversation::getUserId, userId);
        List<AiConversation> owned = conversationMapper.selectList(lqw);
        if (owned.size() != conversationIds.size()) {
            throw new ServiceException("存在不存在或无权删除的会话");
        }
        // 先删消息再删会话；两张表都是逻辑删除，保留数据便于审计
        messageMapper.delete(Wrappers.lambdaQuery(AiMessage.class).in(AiMessage::getConversationId, conversationIds));
        conversationMapper.deleteByIds(conversationIds);
        return true;
    }

    /**
     * 用首条提问生成会话标题
     *
     * @param content 提问内容
     * @return 会话标题
     */
    private String buildTitle(String content) {
        String normalized = content == null ? "" : content.trim().replaceAll("\\s+", " ");
        String title = StringUtils.substring(normalized, 0, AiConstants.TITLE_MAX_LENGTH);
        return StringUtils.isBlank(title) ? "新会话" : title;
    }

    /**
     * 解析消息上保存的知识库引用
     *
     * @param refJson 引用 JSON
     * @return 引用列表（未命中或解析失败返回空列表）
     */
    private List<AiReferenceVo> parseReferences(String refJson) {
        if (StringUtils.isBlank(refJson)) {
            return new ArrayList<>();
        }
        try {
            List<AiReferenceVo> references = JsonUtils.parseObject(refJson,
                new TypeReference<List<AiReferenceVo>>() {
                });
            return references == null ? new ArrayList<>() : references;
        } catch (Exception e) {
            log.warn("解析 AI 消息的知识库引用失败，refJson={}", refJson, e);
            return new ArrayList<>();
        }
    }

}
