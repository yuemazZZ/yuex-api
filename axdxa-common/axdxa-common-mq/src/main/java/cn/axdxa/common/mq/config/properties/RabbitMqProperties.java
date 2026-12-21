package cn.axdxa.common.mq.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * RabbitMQ 配置属性
 *
 * @author axdxa
 */
@Data
@ConfigurationProperties(prefix = "mq")
public class RabbitMqProperties {

    /**
     * 是否启用 MQ（默认关闭）
     */
    private Boolean enabled = false;

    /**
     * RabbitMQ 连接配置
     */
    private RabbitConfig rabbitmq = new RabbitConfig();

    /**
     * 生产者配置
     */
    private ProducerConfig producer = new ProducerConfig();

    /**
     * 消费者配置
     */
    private ConsumerConfig consumer = new ConsumerConfig();

    /**
     * 幂等配置
     */
    private IdempotentConfig idempotent = new IdempotentConfig();

    /**
     * RabbitMQ 连接配置
     */
    @Data
    public static class RabbitConfig {
        /** 主机 */
        private String host = "127.0.0.1";
        /** 端口 */
        private Integer port = 5672;
        /** 用户名 */
        private String username = "guest";
        /** 密码 */
        private String password = "guest";
        /** 虚拟主机 */
        private String virtualHost = "/";
    }

    /**
     * 生产者配置
     */
    @Data
    public static class ProducerConfig {
        /** 是否启用发送确认 */
        private Boolean confirmEnabled = true;
        /** 是否启用返回回调（消息无法路由时） */
        private Boolean returnsEnabled = true;
    }

    /**
     * 消费者配置
     */
    @Data
    public static class ConsumerConfig {
        /** 默认并发消费者数量 */
        private Integer concurrency = 5;
        /** 最大并发消费者数量 */
        private Integer maxConcurrency = 10;
        /** 预取数量（QoS） */
        private Integer prefetchCount = 10;
        /** 重试次数 */
        private Integer maxAttempts = 3;
        /** 重试初始间隔（毫秒） */
        private Long initialInterval = 1000L;
        /** 重试倍数 */
        private Double multiplier = 2.0;
        /** 重试最大间隔（毫秒） */
        private Long maxInterval = 10000L;
    }

    /**
     * 幂等配置
     */
    @Data
    public static class IdempotentConfig {
        /** 是否启用消费幂等 */
        private Boolean enabled = true;
        /** 幂等记录 TTL（秒，默认1小时） */
        private Long ttl = 3600L;
        /** Redis key 前缀 */
        private String keyPrefix = "mq:idempotent:";
    }
}
