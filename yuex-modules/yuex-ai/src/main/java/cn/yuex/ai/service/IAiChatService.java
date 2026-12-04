package cn.yuex.ai.service;

import cn.yuex.ai.domain.bo.AiChatBo;
import cn.yuex.ai.domain.vo.AiChatVo;

/**
 * AI 对话服务
 *
 * @author yuex
 * @date 2026-12-04
 */
public interface IAiChatService {

    /**
     * 非流式问答（一次返回完整回答）
     *
     * @param bo       对话请求
     * @param userId   当前用户ID
     * @param userType 用户类型
     * @return 对话结果
     */
    AiChatVo chat(AiChatBo bo, Long userId, String userType);

    /**
     * 流式问答（模型逐段输出，经监听器推送到前端）
     *
     * @param bo       对话请求
     * @param userId   当前用户ID
     * @param userType 用户类型
     * @param listener 流式事件监听器
     * @return 对话结果（完整内容，客户端提前断开时为已生成部分）
     */
    AiChatVo streamChat(AiChatBo bo, Long userId, String userType, AiChatStreamListener listener);

}
