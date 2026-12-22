package cn.axdxa.biz.ai.agent.session;

import cn.axdxa.biz.ai.agent.domain.AiAgent;
import cn.axdxa.biz.ai.agent.domain.AiAgentVersion;
import cn.axdxa.biz.ai.agent.domain.dto.AgentConfigDTO;
import cn.axdxa.biz.ai.agent.domain.dto.AiAgentCallContext;
import cn.axdxa.biz.ai.agent.enums.AiAgentCallerType;
import cn.axdxa.biz.ai.domain.dto.AiResolvedModel;
import cn.axdxa.common.core.service.ai.AiAgentErrorCode;
import cn.axdxa.common.core.service.ai.AiAgentInvokeException;
import cn.axdxa.common.core.service.ai.AiAgentInvokeRequest;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.redis.utils.RedisUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.SessionAttributes;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.compaction.CompactionTrigger;
import org.springframework.ai.session.compaction.CompositeCompactionTrigger;
import org.springframework.ai.session.compaction.TokenCountTrigger;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 智能体会话记忆管理（Spring AI 2.1 Session API：数据库会话事件日志 + 内建上下文压缩）
 *
 * <p>会话 ID 由服务端根据 scope 计算，调用方只能传 sessionKey 与 endUser：
 * longTermScope = agentCode:callerType:callerIdentity:userType:userId；
 * sessionId = sha256Hex(longTermScope + ":" + sessionKey)。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentSessionManager {

    /** Session API 会话服务（由 AiSessionConfig 显式装配） */
    private final SessionService sessionService;

    /**
     * 准备会话：校验 endUser / sessionKey、计算 sessionId、findOrCreate 会话并读取活动视图消息
     *
     * @param agent   智能体
     * @param version 版本
     * @param config  版本配置
     * @param context 调用来源
     * @param request 调用请求
     * @return 会话上下文；配置未启用会话时返回 null
     */
    public PreparedSession prepare(AiAgent agent, AiAgentVersion version, AgentConfigDTO config,
                                   AiAgentCallContext context, AiAgentInvokeRequest request) {
        AgentConfigDTO.SessionConfig sessionConfig = config.getSession();
        if (sessionConfig == null || !Boolean.TRUE.equals(sessionConfig.getEnabled())) {
            return null;
        }
        String sessionKey = StringUtils.trimToNull(request.getSessionKey());
        if (sessionKey == null || !sessionKey.matches("^[A-Za-z0-9_-]{8,64}$")) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID,
                "开启会话记忆的智能体必须传 sessionKey（8~64 位字母、数字、下划线、中划线）");
        }
        AgentScope scope = resolveScope(agent, context, request);
        String longTermScope = scope.longTermScope();
        String sessionId = sha256Hex(longTermScope + ":" + sessionKey);

        int ttlDays = sessionConfig.getTtlDays() == null ? 30 : sessionConfig.getTtlDays();
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put(SessionAttributes.PRINCIPAL_NAME, scope.userType() + ":" + scope.userId());
        metadata.put(SessionAttributes.AGENT_NAME, agent.getAgentCode());
        metadata.put(SessionAttributes.AGENT_VERSION, String.valueOf(version.getVersionNo()));
        metadata.put("callerType", scope.callerType().getCode());
        metadata.put("callerIdentity", scope.callerIdentity());
        metadata.put("userType", scope.userType());
        metadata.put("userId", scope.userId());
        metadata.put("sessionKey", sessionKey);
        // 同一 sessionId 串行：拿不到锁（等待 3 秒）即明确报忙，防止并发请求交错读写同一会话历史
        RLock lock = RedisUtils.getClient().getLock("ai:agent:session:lock:" + sessionId);
        boolean locked;
        try {
            locked = lock.tryLock(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_BUSY, "会话正在处理中，请稍后重试");
        } catch (Exception e) {
            log.warn("获取智能体会话锁失败，sessionId={}", sessionId);
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "会话存储不可用，请稍后重试");
        }
        if (!locked) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_BUSY, "该会话正在处理上一轮请求，请稍后重试");
        }
        try {
            sessionService.findOrCreate(CreateSessionRequest.builder()
                .id(sessionId)
                .timeToLive(Duration.ofDays(ttlDays))
                .metadata(metadata)
                .build());
            List<Message> history = sessionService.getActiveMessages(sessionId);
            return new PreparedSession(sessionId, history == null ? List.of() : history, sessionKey,
                scope.userId(), scope.userType(), scope.callerType(), lock);
        } catch (Exception e) {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
            log.warn("读取或创建智能体会话失败，agentCode={}, sessionKey={}, error={}",
                agent.getAgentCode(), sessionKey, e.getClass().getSimpleName());
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "会话存储不可用，请稍后重试或联系管理员");
        }
    }

    /**
     * 释放会话串行锁（会话未开启或已被释放时安全无操作）
     *
     * @param session 会话上下文
     */
    public void release(PreparedSession session) {
        if (session == null || session.lock() == null) {
            return;
        }
        try {
            if (session.lock().isHeldByCurrentThread()) {
                session.lock().unlock();
            }
        } catch (Exception e) {
            log.warn("释放智能体会话锁失败（将等待租约自动过期），sessionId={}", session.sessionId());
        }
    }

    /**
     * 解析用户与调用方身份并计算长期记忆 scope（会话 scope = longTermScope + sessionKey）
     *
     * @param agent   智能体
     * @param context 调用来源
     * @param request 调用请求
     * @return 身份 scope
     */
    public AgentScope resolveScope(AiAgent agent, AiAgentCallContext context, AiAgentInvokeRequest request) {
        AiAgentCallerType callerType = context.getCallerType() == null ? AiAgentCallerType.SERVICE : context.getCallerType();
        String userId;
        String userType;
        String callerIdentity;
        if (callerType == AiAgentCallerType.ADMIN_DEBUG) {
            // 管理端调试固定按登录管理员隔离，不接受入参伪造
            if (context.getCreateBy() == null) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "无法确定当前管理员身份，不能开启会话 / 记忆调试");
            }
            userId = String.valueOf(context.getCreateBy());
            userType = "SYS_USER";
            callerIdentity = "admin";
        } else {
            userId = StringUtils.trimToNull(request.getEndUser());
            if (userId == null) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID,
                    "开启会话记忆或长期记忆的智能体必须传 endUser");
            }
            userType = StringUtils.trimToNull(request.getUserType());
            if (userType == null) {
                userType = "END_USER";
            }
            if (!userType.matches("^[A-Za-z0-9_]{2,32}$")) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INPUT_INVALID,
                    "userType 格式不合法（2~32 位字母、数字、下划线）");
            }
            if (callerType == AiAgentCallerType.HTTP) {
                callerIdentity = context.getCallerId() == null ? "unknown" : String.valueOf(context.getCallerId());
            } else {
                callerIdentity = StringUtils.trimToNull(context.getCallerName());
                if (callerIdentity == null) {
                    callerIdentity = "service";
                }
            }
        }
        String longTermScope = agent.getAgentCode() + ":" + callerType.getCode() + ":" + callerIdentity
            + ":" + userType + ":" + userId;
        return new AgentScope(longTermScope, userId, userType, callerIdentity, callerType);
    }

    /**
     * 追加一轮对话（用户消息 + 最终助手消息）
     *
     * <p>事件 ID 由 sessionId + turnBase + 角色后缀派生，同一 requestId / runId 重试时幂等（SessionService
     * 对已存在事件 ID 的追加是 no-op），不会重复写入同一轮。</p>
     *
     * @param session       会话上下文
     * @param userText      用户消息文本（渲染后的模板）
     * @param assistantText 助手最终文本
     * @param turnBase      本轮幂等基（requestId，空则 runId）
     */
    public void appendTurn(PreparedSession session, String userText, String assistantText, String turnBase) {
        if (session == null) {
            return;
        }
        String base = StringUtils.isNotBlank(turnBase) ? turnBase : UUID.randomUUID().toString();
        String prefix = session.sessionId() + "-" + base;
        try {
            Map<String, Object> metadata = Map.of("source", "ai-agent", "sessionKey", session.sessionKey());
            sessionService.appendEvent(SessionEvent.builder()
                .id(prefix + "-u")
                .sessionId(session.sessionId())
                .message(new UserMessage(userText == null ? "" : userText))
                .metadata(metadata)
                .build());
            if (assistantText != null && !assistantText.isEmpty()) {
                sessionService.appendEvent(SessionEvent.builder()
                    .id(prefix + "-a")
                    .sessionId(session.sessionId())
                    .message(new AssistantMessage(assistantText))
                    .metadata(metadata)
                    .build());
            }
        } catch (Exception e) {
            log.warn("写入智能体会话事件失败（不影响本次结果返回），sessionId={}, error={}",
                session.sessionId(), e.getClass().getSimpleName());
        }
    }

    /**
     * 按版本配置执行上下文压缩（Spring AI 2.1 内建 trigger + window strategy）
     *
     * @param session  会话上下文
     * @param config   版本配置
     * @param resolved 本轮解析出的模型（用于计算 token 阈值）
     */
    public void compactIfNeeded(PreparedSession session, AgentConfigDTO config, AiResolvedModel resolved) {
        if (session == null || config.getSession() == null || !Boolean.TRUE.equals(config.getSession().getEnabled())) {
            return;
        }
        AgentConfigDTO.CompactionConfig compaction = config.getSession().getCompaction();
        if (compaction == null || Boolean.FALSE.equals(compaction.getEnabled())) {
            return;
        }
        int maxTurns = compaction.getMaxTurns() == null ? 20 : Math.max(2, compaction.getMaxTurns());
        int keepRecent = compaction.getKeepRecentTurns() == null ? 10 : Math.max(1, compaction.getKeepRecentTurns());
        if (keepRecent >= maxTurns) {
            keepRecent = Math.max(1, maxTurns - 1);
        }
        BigDecimal ratio = compaction.getTokenThresholdRatio() == null
            ? new BigDecimal("0.7") : compaction.getTokenThresholdRatio();
        List<CompactionTrigger> triggers = new ArrayList<>();
        triggers.add(new TurnCountTrigger(maxTurns));
        if (resolved != null && resolved.getContextWindow() != null && resolved.getMaxOutputTokens() != null) {
            int budget = resolved.getContextWindow() - resolved.getMaxOutputTokens();
            int threshold = (int) Math.floor(budget * ratio.doubleValue());
            if (threshold > 0) {
                triggers.add(TokenCountTrigger.builder().threshold(threshold).build());
            }
        }
        CompactionTrigger trigger = triggers.size() == 1 ? triggers.get(0)
            : CompositeCompactionTrigger.anyOf(triggers.toArray(new CompactionTrigger[0]));
        WindowCompactionStrategy strategy = WindowCompactionStrategy.builder().lastTurns(keepRecent).build();
        try {
            sessionService.compact(session.sessionId(), trigger, strategy);
        } catch (Exception e) {
            log.warn("智能体会话上下文压缩失败（不影响本次结果返回），sessionId={}, error={}",
                session.sessionId(), e.getClass().getSimpleName());
        }
    }

    /**
     * 计算 SHA-256 十六进制（小写）
     *
     * @param text 文本
     * @return 十六进制摘要
     */
    public static String sha256Hex(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /**
     * 解析后的会话上下文
     *
     * @param sessionId  服务端计算的会话 ID（sha256）
     * @param history    活动视图的历史消息（供本次拼 prompt）
     * @param sessionKey 调用方传入的会话编号
     * @param userId     最终用户标识
     * @param userType   最终用户类型
     * @param callerType 调用来源
     * @param lock       会话串行锁（未开启会话为 null）
     */
    public record PreparedSession(String sessionId, List<Message> history, String sessionKey,
                                  String userId, String userType, AiAgentCallerType callerType, RLock lock) {
    }

    /**
     * 用户与调用方身份 scope（长期记忆即按此隔离；会话在此基础上再加 sessionKey）
     *
     * @param longTermScope  长期记忆 scope 字符串
     * @param userId         最终用户标识
     * @param userType       最终用户类型
     * @param callerIdentity 调用方维度（HTTP=callerId，SERVICE=callerName，ADMIN_DEBUG=admin）
     * @param callerType     调用来源
     */
    public record AgentScope(String longTermScope, String userId, String userType, String callerIdentity,
                             AiAgentCallerType callerType) {
    }
}
