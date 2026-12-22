package cn.axdxa.biz.ai.agent.open;

import cn.axdxa.biz.ai.agent.domain.AiAgent;
import cn.axdxa.biz.ai.agent.domain.AiAgentCaller;
import cn.axdxa.biz.ai.agent.domain.dto.AgentCallerContext;
import cn.axdxa.biz.ai.agent.mapper.AiAgentMapper;
import cn.axdxa.biz.ai.agent.service.IAiAgentCallerService;
import cn.axdxa.biz.ai.config.AiProperties;
import cn.axdxa.biz.ai.security.AiCredentialCipher;
import cn.axdxa.common.core.service.ai.AiAgentErrorCode;
import cn.axdxa.common.core.service.ai.AiAgentInvokeException;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.redis.utils.RedisUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RateType;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;

/**
 * 外部调用签名认证服务（/open/ai/agent/** 专用，不使用后台用户 token）
 *
 * <p>校验顺序：AppKey 存在且启用 → 时间戳窗口 → HMAC 签名 → Nonce 防重放 → IP 白名单 →
 * 是否授权该 agentCode → QPS 限流。全部通过后由调用方获取并发许可并负责释放。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentOpenAuthService {

    /** AppKey 请求头 */
    public static final String HEADER_APP_KEY = "X-App-Key";

    /** 毫秒时间戳请求头 */
    public static final String HEADER_TIMESTAMP = "X-Timestamp";

    /** 随机串请求头 */
    public static final String HEADER_NONCE = "X-Nonce";

    /** HMAC-SHA256 签名请求头 */
    public static final String HEADER_SIGNATURE = "X-Signature";

    /** 幂等请求ID 请求头 */
    public static final String HEADER_REQUEST_ID = "X-Request-Id";

    /** 时间戳允许偏差（毫秒） */
    private static final long TIMESTAMP_WINDOW_MS = 5 * 60 * 1000L;

    /** Nonce 防重放保留时间 */
    private static final Duration NONCE_TTL = Duration.ofMinutes(10);

    /** 调用方服务 */
    private final IAiAgentCallerService callerService;

    /** 智能体 Mapper（取 agentId 做授权校验） */
    private final AiAgentMapper agentMapper;

    /** 凭据加解密组件 */
    private final AiCredentialCipher credentialCipher;

    /** AI 模块配置（默认限流值） */
    private final AiProperties aiProperties;

    /** 进程内按调用方的并发许可（单体部署足够；多实例时退化为每实例上限） */
    private final ConcurrentHashMap<String, Semaphore> concurrencyGates = new ConcurrentHashMap<>();

    /**
     * 校验签名与授权并返回调用方上下文
     *
     * @param request   HTTP 请求
     * @param rawBody   原始请求体（用于签名摘要）
     * @param agentCode 路径中的智能体编码
     * @return 调用方上下文
     */
    public AgentCallerContext authenticate(HttpServletRequest request, String rawBody, String agentCode) {
        return authenticateInternal(request, rawBody, agentCode);
    }

    /**
     * 仅校验调用方身份（任务状态 / 取消接口使用，不校验具体 agentCode 授权；由任务归属校验兜底）
     *
     * @param request HTTP 请求
     * @param rawBody 原始请求体（GET 传空串）
     * @return 调用方上下文
     */
    public AgentCallerContext authenticateCaller(HttpServletRequest request, String rawBody) {
        return authenticateInternal(request, rawBody, null);
    }

    /**
     * 认证实现（agentCode 为空时跳过智能体授权校验）
     *
     * @param request   HTTP 请求
     * @param rawBody   原始请求体
     * @param agentCode 智能体编码（可空）
     * @return 调用方上下文
     */
    private AgentCallerContext authenticateInternal(HttpServletRequest request, String rawBody, String agentCode) {
        String appKey = trimHeader(request.getHeader(HEADER_APP_KEY));
        String timestamp = trimHeader(request.getHeader(HEADER_TIMESTAMP));
        String nonce = trimHeader(request.getHeader(HEADER_NONCE));
        String signature = trimHeader(request.getHeader(HEADER_SIGNATURE));
        if (appKey == null || timestamp == null || nonce == null || signature == null
            || appKey.length() > 64 || timestamp.length() > 20 || nonce.length() > 64 || signature.length() != 64) {
            throw authInvalid();
        }
        if (!nonce.matches("^[A-Za-z0-9_-]{8,64}$")) {
            throw authInvalid();
        }
        // 1. AppKey 存在且调用方启用
        AiAgentCaller caller = callerService.getByAppKey(appKey);
        if (caller == null) {
            throw authInvalid();
        }
        if (!"0".equals(caller.getStatus())) {
            throw new AiAgentInvokeException(AiAgentErrorCode.CALLER_FORBIDDEN, "调用方已停用");
        }
        // 2. 时间戳窗口
        long ts;
        try {
            ts = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw authInvalid();
        }
        if (Math.abs(System.currentTimeMillis() - ts) > TIMESTAMP_WINDOW_MS) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AUTH_INVALID, "请求时间戳已过期");
        }
        // 3. 验签（常量时间比较）；解密密钥失败同样视为认证失败，不泄露细节
        String secret;
        try {
            secret = credentialCipher.decrypt(caller.getCallerId(), caller.getSecretCiphertext());
        } catch (Exception e) {
            throw authInvalid();
        }
        String path = request.getRequestURI();
        String expected = sign(secret, appKey, timestamp, nonce, request.getMethod(), path, rawBody == null ? "" : rawBody);
        boolean matched = MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
            signature.toLowerCase().getBytes(StandardCharsets.US_ASCII));
        if (!matched) {
            throw authInvalid();
        }
        // 4. Nonce 防重放（验签通过后才占用，避免被伪造请求污染）
        boolean fresh;
        try {
            fresh = RedisUtils.setObjectIfAbsent("ai:agent:nonce:" + appKey + ":" + nonce, "1", NONCE_TTL);
        } catch (Exception e) {
            log.warn("AI 智能体开放接口 Nonce 存储不可用");
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "服务暂时不可用，请稍后重试");
        }
        if (!fresh) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AUTH_INVALID, "重复请求（Nonce 已使用）");
        }
        // 5. IP 白名单
        if (StringUtils.isNotBlank(caller.getAllowedIps())) {
            String remote = request.getRemoteAddr();
            boolean allowed = false;
            for (String ip : caller.getAllowedIps().split(",")) {
                if (ip.trim().equals(remote)) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) {
                throw new AiAgentInvokeException(AiAgentErrorCode.CALLER_FORBIDDEN, "来源 IP 不在白名单内");
            }
        }
        // 6. 该调用方是否已授权该智能体（任务状态 / 取消接口不涉及 agentCode，只校验调用方身份）
        if (agentCode != null) {
            AiAgent agent = agentMapper.selectOne(com.baomidou.mybatisplus.core.toolkit.Wrappers.<AiAgent>lambdaQuery()
                .eq(AiAgent::getAgentCode, agentCode));
            if (agent == null) {
                throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_NOT_FOUND, "智能体不存在：" + agentCode);
            }
            if (!callerService.isAgentGranted(caller.getCallerId(), agent.getAgentId())) {
                throw new AiAgentInvokeException(AiAgentErrorCode.CALLER_FORBIDDEN, "调用方未获授权调用该智能体");
            }
        }
        // 7. 按调用方的 QPS 限流
        int qps = caller.getRateLimitQps() != null && caller.getRateLimitQps() > 0
            ? caller.getRateLimitQps() : Math.max(1, aiProperties.getDefaultCallerQps());
        try {
            long permits = RedisUtils.rateLimiter("ai:agent:rl:" + caller.getCallerId() + ":" + qps, RateType.OVERALL, qps, 1);
            if (permits < 0) {
                throw new AiAgentInvokeException(AiAgentErrorCode.RATE_LIMITED, "请求过于频繁，请稍后重试");
            }
        } catch (AiAgentInvokeException e) {
            throw e;
        } catch (Exception e) {
            log.warn("AI 智能体开放接口限流组件不可用");
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_INTERNAL_ERROR, "服务暂时不可用，请稍后重试");
        }

        int concurrency = caller.getConcurrencyLimit() != null && caller.getConcurrencyLimit() > 0
            ? caller.getConcurrencyLimit() : Math.max(1, aiProperties.getDefaultCallerConcurrency());
        AgentCallerContext context = new AgentCallerContext();
        context.setCallerId(caller.getCallerId());
        context.setCallerCode(caller.getCallerCode());
        context.setCallerName(caller.getCallerName());
        context.setAppKey(caller.getAppKey());
        context.setRateLimitQps(qps);
        context.setConcurrencyLimit(concurrency);
        return context;
    }

    /**
     * 获取调用方并发许可（非阻塞，拿不到立即失败）
     *
     * @param context 调用方上下文
     */
    public void acquireConcurrency(AgentCallerContext context) {
        String key = gateKey(context);
        Semaphore semaphore = concurrencyGates.computeIfAbsent(key, k -> new Semaphore(context.getConcurrencyLimit(), true));
        if (!semaphore.tryAcquire()) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_BUSY, "调用方并发已达上限，请稍后重试");
        }
    }

    /**
     * 释放调用方并发许可
     *
     * @param context 调用方上下文
     */
    public void releaseConcurrency(AgentCallerContext context) {
        if (context == null) {
            return;
        }
        Semaphore semaphore = concurrencyGates.get(gateKey(context));
        if (semaphore != null) {
            semaphore.release();
        }
    }

    /**
     * 计算 HMAC-SHA256 签名（十六进制小写）
     *
     * @param secret    签名密钥
     * @param appKey    AppKey
     * @param timestamp 毫秒时间戳字符串
     * @param nonce     Nonce
     * @param method    HTTP 方法
     * @param path      请求路径（不含域名与查询串）
     * @param rawBody   原始请求体
     * @return 签名十六进制串
     */
    public static String sign(String secret, String appKey, String timestamp, String nonce,
                              String method, String path, String rawBody) {
        String canonical = appKey + "\n" + timestamp + "\n" + nonce + "\n" + method + "\n" + path + "\n" + sha256Hex(rawBody);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC-SHA256 不可用", e);
        }
    }

    /**
     * 计算字符串 SHA-256 十六进制摘要（小写）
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
     * 构造统一的认证失败异常（不区分具体原因，防枚举）
     *
     * @return 异常
     */
    private AiAgentInvokeException authInvalid() {
        return new AiAgentInvokeException(AiAgentErrorCode.AUTH_INVALID, "认证失败");
    }

    /**
     * 并发闸门 key
     *
     * @param context 调用方上下文
     * @return key
     */
    private String gateKey(AgentCallerContext context) {
        return context.getCallerId() + ":" + context.getConcurrencyLimit();
    }

    /**
     * 读取并 trim 请求头
     *
     * @param value 原始请求头
     * @return trim 后的值；空白返回 null
     */
    private String trimHeader(String value) {
        return StringUtils.isBlank(value) ? null : value.trim();
    }
}
