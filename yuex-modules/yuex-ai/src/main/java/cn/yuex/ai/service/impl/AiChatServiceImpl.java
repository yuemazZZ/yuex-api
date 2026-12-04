package cn.yuex.ai.service.impl;

import cn.yuex.ai.client.CompletionResult;
import cn.yuex.ai.client.LlmMessage;
import cn.yuex.ai.client.OpenAiCompatibleClient;
import cn.yuex.ai.config.AiConfigResolver;
import cn.yuex.ai.config.AiRuntimeConfig;
import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.domain.AiConversation;
import cn.yuex.ai.domain.AiMessage;
import cn.yuex.ai.domain.bo.AiChatBo;
import cn.yuex.ai.domain.vo.AiChatVo;
import cn.yuex.ai.domain.vo.AiReferenceVo;
import cn.yuex.ai.domain.vo.AiUsageVo;
import cn.yuex.ai.enums.AiMessageRole;
import cn.yuex.ai.enums.AiMessageStatus;
import cn.yuex.ai.knowledge.KnowledgeRetriever;
import cn.yuex.ai.mapper.AiConversationMapper;
import cn.yuex.ai.mapper.AiMessageMapper;
import cn.yuex.ai.service.AiChatStreamListener;
import cn.yuex.ai.service.IAiChatService;
import cn.yuex.ai.service.IAiConversationService;
import cn.yuex.common.core.exception.ServiceException;
import cn.yuex.common.core.utils.StringUtils;
import cn.yuex.common.json.utils.JsonUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * AI 对话服务实现
 *
 * <p>一次对话的固定流程：</p>
 * <ol>
 *     <li>校验功能开关与密钥（未开启时直接给出可操作提示，不建会话）；</li>
 *     <li>定位/新建会话，读取最近若干轮历史；</li>
 *     <li>保存用户提问，通知前端会话ID（流式模式）；</li>
 *     <li>知识库召回，命中结果拼进系统提示词；</li>
 *     <li>调用模型（流式/非流式），流式时逐段推送；</li>
 *     <li>保存助手回答与 token 用量，更新会话统计。</li>
 * </ol>
 *
 * <p>失败与中断也要落库：用户「问过但没答上」的问题，是后续补知识库、调提示词的第一手材料。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class AiChatServiceImpl implements IAiChatService {

    private final AiConfigResolver configResolver;

    private final IAiConversationService conversationService;

    private final AiConversationMapper conversationMapper;

    private final AiMessageMapper messageMapper;

    private final KnowledgeRetriever knowledgeRetriever;

    private final OpenAiCompatibleClient modelClient;

    /**
     * 非流式问答
     *
     * @param bo       对话请求
     * @param userId   当前用户ID
     * @param userType 用户类型
     * @return 对话结果
     */
    @Override
    public AiChatVo chat(AiChatBo bo, Long userId, String userType) {
        return doChat(bo, userId, userType, null);
    }

    /**
     * 流式问答
     *
     * @param bo       对话请求
     * @param userId   当前用户ID
     * @param userType 用户类型
     * @param listener 流式事件监听器
     * @return 对话结果
     */
    @Override
    public AiChatVo streamChat(AiChatBo bo, Long userId, String userType, AiChatStreamListener listener) {
        return doChat(bo, userId, userType, listener);
    }

    /**
     * 对话主流程
     *
     * @param bo       对话请求
     * @param userId   当前用户ID
     * @param userType 用户类型
     * @param listener 流式事件监听器（null 表示非流式）
     * @return 对话结果
     */
    private AiChatVo doChat(AiChatBo bo, Long userId, String userType, AiChatStreamListener listener) {
        if (userId == null) {
            throw new ServiceException("登录状态已失效，请重新登录后再使用 AI 助手");
        }
        String content = StringUtils.trim(bo.getContent());
        if (StringUtils.isBlank(content)) {
            throw new ServiceException("提问内容不能为空");
        }

        // 1、先校验开关与密钥：未开启时建出空会话没有意义
        String requestScene = StringUtils.defaultIfBlank(StringUtils.trim(bo.getScene()), AiConstants.DEFAULT_SCENE);
        AiRuntimeConfig config = configResolver.resolve(requestScene);

        // 2、定位会话：带 ID 就续聊（校验归属），否则新建
        AiConversation conversation;
        if (bo.getConversationId() == null) {
            conversation = conversationService.createConversation(userId, userType, requestScene, content);
        } else {
            conversation = conversationService.getOwnedConversation(bo.getConversationId(), userId);
        }
        // 会话已有场景优先：同一个会话里切场景会让上下文语义漂移
        String scene = StringUtils.defaultIfBlank(conversation.getScene(), requestScene);
        if (!StringUtils.equals(scene, config.getScene())) {
            config = configResolver.resolve(scene);
        }

        // 3、读历史（在本轮提问落库之前读，避免把当前提问重复带进上下文）
        List<AiMessage> history = conversationService.loadRecentMessages(
            conversation.getConversationId(), config.getHistoryRounds());
        long startedAt = System.currentTimeMillis();
        AiMessage userMessage = saveMessage(conversation.getConversationId(), userId,
            AiMessageRole.USER, content, config, AiMessageStatus.SUCCESS, null, 0, null, null);
        if (listener != null) {
            listener.onConversation(conversation.getConversationId(), userMessage.getMessageId());
        }

        // 4、知识库召回（检索失败已在检索器里降级为空列表，不阻断对话）
        boolean useKnowledge = bo.getUseKnowledge() == null
            ? Boolean.TRUE.equals(config.getRagEnabled()) : bo.getUseKnowledge();
        List<AiReferenceVo> references = new ArrayList<>();
        if (useKnowledge && Boolean.TRUE.equals(config.getRagEnabled())) {
            String retrievalQuery = buildRetrievalQuery(history, content);
            references = knowledgeRetriever.retrieve(retrievalQuery, config.getRagTopK(), config.getRagMinScore());
        }
        if (listener != null && !references.isEmpty()) {
            listener.onReferences(references);
        }

        // 5、组装模型请求：system 提示词 + 历史 + 本轮提问
        List<LlmMessage> messages = new ArrayList<>(history.size() + 2);
        messages.add(new LlmMessage(AiMessageRole.SYSTEM.getCode(), buildSystemPrompt(config, references)));
        for (AiMessage historyMessage : history) {
            messages.add(new LlmMessage(historyMessage.getRole(), historyMessage.getContent()));
        }
        messages.add(new LlmMessage(AiMessageRole.USER.getCode(), content));

        // 6、调用模型
        CompletionResult completion;
        try {
            completion = listener == null
                ? modelClient.chat(config, messages)
                : modelClient.chatStream(config, messages, listener::onDelta);
        } catch (Exception e) {
            int latency = (int) (System.currentTimeMillis() - startedAt);
            String errorMsg = StringUtils.abbreviate(
                StringUtils.defaultIfBlank(e.getMessage(), "AI 服务调用失败"), AiConstants.ERROR_MSG_MAX_LENGTH);
            saveMessage(conversation.getConversationId(), userId, AiMessageRole.ASSISTANT, "",
                config, AiMessageStatus.FAILED, errorMsg, latency, null, null);
            touchConversation(conversation);
            log.error("AI 对话失败，conversationId={}，userId={}", conversation.getConversationId(), userId, e);
            if (e instanceof ServiceException serviceException) {
                throw serviceException;
            }
            throw new ServiceException("AI 服务调用失败：{}", e.getMessage());
        }

        // 7、保存回答：客户端断开时只保留已生成的部分内容，并标记失败便于排查
        int latencyMs = (int) (System.currentTimeMillis() - startedAt);
        AiMessageStatus status = completion.isAborted() ? AiMessageStatus.FAILED : AiMessageStatus.SUCCESS;
        String errorMsg = completion.isAborted() ? "客户端提前断开连接，仅保存已生成的部分内容" : null;
        AiMessage assistantMessage = saveMessage(conversation.getConversationId(), userId,
            AiMessageRole.ASSISTANT, completion.getContent(), config, status, errorMsg,
            latencyMs, completion, references);
        touchConversation(conversation);

        return buildChatVo(conversation.getConversationId(), userMessage.getMessageId(),
            assistantMessage.getMessageId(), completion, references, latencyMs);
    }

    /**
     * 保存一条消息
     *
     * @param conversationId 会话ID
     * @param userId         用户ID（异步线程无登录态，显式写入审计字段）
     * @param role           角色
     * @param content        内容
     * @param config         运行时配置
     * @param status         状态
     * @param errorMsg       失败原因
     * @param latencyMs      耗时（毫秒）
     * @param completion     模型结果（可为 null）
     * @param references     知识库引用（可为空）
     * @return 已落库的消息
     */
    private AiMessage saveMessage(Long conversationId, Long userId, AiMessageRole role, String content,
                                  AiRuntimeConfig config, AiMessageStatus status, String errorMsg,
                                  int latencyMs, CompletionResult completion, List<AiReferenceVo> references) {
        AiMessage message = new AiMessage();
        message.setConversationId(conversationId);
        message.setRole(role.getCode());
        message.setContent(content);
        message.setStatus((status == null ? AiMessageStatus.SUCCESS : status).getCode());
        message.setErrorMsg(errorMsg);
        message.setModel(config.getModel());
        message.setLatencyMs(latencyMs);
        if (completion != null) {
            message.setPromptTokens(completion.getPromptTokens());
            message.setCompletionTokens(completion.getCompletionTokens());
            message.setTotalTokens(completion.getTotalTokens());
        }
        if (references != null && !references.isEmpty()) {
            message.setRefJson(JsonUtils.toJsonString(references));
        }
        message.setCreateBy(userId);
        message.setUpdateBy(userId);
        messageMapper.insert(message);
        return message;
    }

    /**
     * 更新会话统计（消息条数、最后消息时间）
     *
     * <p>消息数按实际条数回算而不是简单 +2：失败链路只落了用户消息一条，累加会对不上。</p>
     *
     * @param conversation 会话
     */
    private void touchConversation(AiConversation conversation) {
        Long conversationId = conversation.getConversationId();
        LambdaQueryWrapper<AiMessage> countWrapper = Wrappers.lambdaQuery();
        countWrapper.eq(AiMessage::getConversationId, conversationId);
        Long messageCount = messageMapper.selectCount(countWrapper);

        LambdaUpdateWrapper<AiConversation> updateWrapper = Wrappers.lambdaUpdate();
        updateWrapper.eq(AiConversation::getConversationId, conversationId);
        updateWrapper.set(AiConversation::getMessageCount, messageCount == null ? 0 : messageCount.intValue());
        updateWrapper.set(AiConversation::getLastMessageTime, new Date());
        updateWrapper.set(AiConversation::getUpdateBy, conversation.getUserId());
        updateWrapper.set(AiConversation::getUpdateTime, new Date());
        conversationMapper.update(null, updateWrapper);
    }

    /**
     * 组装系统提示词（基础人设 + 知识库资料）
     *
     * @param config     运行时配置
     * @param references 知识库引用
     * @return 系统提示词
     */
    private String buildSystemPrompt(AiRuntimeConfig config, List<AiReferenceVo> references) {
        String basePrompt = StringUtils.defaultIfBlank(config.getSystemPrompt(), AiConstants.DEFAULT_SYSTEM_PROMPT);
        if (references == null || references.isEmpty()) {
            return basePrompt;
        }
        StringBuilder prompt = new StringBuilder(basePrompt);
        prompt.append("\n\n【知识库资料】");
        int index = 1;
        for (AiReferenceVo reference : references) {
            prompt.append('\n').append(index++).append(". ")
                .append(reference.getTitle()).append('：').append(reference.getContent());
        }
        prompt.append("\n\n回答时优先使用以上资料；资料未覆盖的内容请如实说明，不要编造。");
        return prompt.toString();
    }

    /**
     * 构建检索文本：当前提问 + 上一轮提问
     *
     * <p>追问（如「那怎么改？」）自身几乎没有可检索的词，拼上上一轮提问能显著提高召回率。</p>
     *
     * @param history 历史消息
     * @param content 当前提问
     * @return 检索文本
     */
    private String buildRetrievalQuery(List<AiMessage> history, String content) {
        String lastUserContent = null;
        for (AiMessage message : history) {
            if (AiMessageRole.USER.getCode().equals(message.getRole())) {
                lastUserContent = message.getContent();
            }
        }
        if (StringUtils.isBlank(lastUserContent)) {
            return content;
        }
        return StringUtils.substring(lastUserContent, 0, 100) + " " + content;
    }

    /**
     * 组装对话结果
     *
     * @param conversationId      会话ID
     * @param userMessageId       提问消息ID
     * @param assistantMessageId  回答消息ID
     * @param completion          模型结果
     * @param references          知识库引用
     * @param latencyMs           耗时（毫秒）
     * @return 对话结果
     */
    private AiChatVo buildChatVo(Long conversationId, Long userMessageId, Long assistantMessageId,
                                 CompletionResult completion, List<AiReferenceVo> references, int latencyMs) {
        AiChatVo vo = new AiChatVo();
        vo.setConversationId(conversationId);
        vo.setUserMessageId(userMessageId);
        vo.setAssistantMessageId(assistantMessageId);
        vo.setContent(completion.getContent());
        vo.setReferences(references);
        vo.setLatencyMs(latencyMs);
        if (completion.getPromptTokens() != null || completion.getCompletionTokens() != null
            || completion.getTotalTokens() != null) {
            AiUsageVo usage = new AiUsageVo();
            usage.setPromptTokens(completion.getPromptTokens());
            usage.setCompletionTokens(completion.getCompletionTokens());
            usage.setTotalTokens(completion.getTotalTokens());
            vo.setUsage(usage);
        }
        return vo;
    }

}
