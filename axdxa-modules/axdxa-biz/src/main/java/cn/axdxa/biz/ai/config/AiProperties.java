package cn.axdxa.biz.ai.config;

import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI 模型模块配置项
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Component
@ConfigurationProperties(prefix = "axdxa.ai")
public class AiProperties {

    /**
     * 凭据加密主密钥（Base64 编码的 32 字节 AES-256 密钥，建议通过环境变量 AXDXA_AI_CREDENTIAL_KEY 注入）
     */
    @ToString.Exclude
    private String credentialKey;

    /**
     * 当前凭据加密主密钥版本（默认 v1，随密文记录以便后续密钥轮换）
     */
    private String credentialKeyVersion = "v1";

    /**
     * 单次模型调用的总超时时间（秒）
     */
    private int chatTimeoutSeconds = 60;

    /**
     * 进程内同时进行的模型调用上限（并发闸门）
     */
    private int maxConcurrentCalls = 8;

    /**
     * 智能体运行记录保留天数（SnailJob 清理任务使用）
     */
    private int runRetentionDays = 30;

    /**
     * 外部调用幂等窗口（小时，Redis 幂等状态 TTL）
     */
    private int idempotencyHours = 24;

    /**
     * 外部调用方未单独配置 QPS 时的默认每秒请求上限
     */
    private int defaultCallerQps = 5;

    /**
     * 外部调用方未单独配置并发上限时的默认并发数
     */
    private int defaultCallerConcurrency = 5;

    /**
     * 管理端调试运行记录保存输入 / 输出文本的最大字符数
     */
    private int debugContentMaxChars = 8000;

    /**
     * 单次调用内工具执行的最大轮数（每轮模型可发起一批工具调用）
     */
    private int maxToolIterations = 5;
}
