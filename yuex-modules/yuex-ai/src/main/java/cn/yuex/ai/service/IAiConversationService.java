package cn.yuex.ai.service;

import cn.yuex.ai.domain.AiConversation;
import cn.yuex.ai.domain.AiMessage;
import cn.yuex.ai.domain.bo.AiConversationBo;
import cn.yuex.ai.domain.vo.AiConversationVo;
import cn.yuex.ai.domain.vo.AiMessageVo;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;

import java.util.Collection;
import java.util.List;

/**
 * AI 会话服务
 *
 * @author yuex
 * @date 2026-12-04
 */
public interface IAiConversationService {

    /**
     * 新建会话
     *
     * @param userId       所属用户ID
     * @param userType     用户类型
     * @param scene        使用场景
     * @param firstContent 首条提问（用于生成会话标题）
     * @return 新会话
     */
    AiConversation createConversation(Long userId, String userType, String scene, String firstContent);

    /**
     * 查询会话并校验归属（不存在、已删除、不属于当前用户都会抛业务异常）
     *
     * @param conversationId 会话ID
     * @param userId         当前用户ID
     * @return 会话
     */
    AiConversation getOwnedConversation(Long conversationId, Long userId);

    /**
     * 加载最近若干轮消息（按时间正序，用于拼上下文）
     *
     * @param conversationId 会话ID
     * @param rounds         轮数（1 轮 = 1 问 + 1 答）
     * @return 消息列表（正序）
     */
    List<AiMessage> loadRecentMessages(Long conversationId, int rounds);

    /**
     * 分页查询当前用户的会话列表
     *
     * @param userId    当前用户ID
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 会话分页列表
     */
    TableDataInfo<AiConversationVo> queryMyPageList(Long userId, AiConversationBo bo, PageQuery pageQuery);

    /**
     * 查询会话消息（归属校验，按时间正序返回最近 limit 条）
     *
     * @param conversationId 会话ID
     * @param userId         当前用户ID
     * @param limit          最多返回条数
     * @return 消息列表
     */
    List<AiMessageVo> queryMessages(Long conversationId, Long userId, Integer limit);

    /**
     * 删除当前用户自己的会话（连同消息一起逻辑删除）
     *
     * @param userId 当前用户ID
     * @param ids    会话ID集合
     * @return 是否删除成功
     */
    Boolean deleteMyConversations(Long userId, Collection<Long> ids);

}
