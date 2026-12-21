package cn.axdxa.common.mq.config;

import cn.axdxa.common.mq.callback.PublisherConfirmCallback;
import cn.axdxa.common.mq.callback.PublisherReturnsCallback;
import cn.axdxa.common.mq.config.properties.RabbitMqProperties;
import cn.axdxa.common.mq.converter.JsonMessageConverter;
import cn.axdxa.common.mq.core.IdempotentMessageHandler;
import cn.axdxa.common.mq.core.MqProducer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;

import java.time.Duration;

/**
 * RabbitMQ 自动配置
 *
 * @author axdxa
 */
@Slf4j
@AutoConfiguration
@ConditionalOnProperty(prefix = "mq", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(RabbitMqProperties.class)
public class RabbitMqAutoConfiguration {

    /**
     * 连接工厂
     *
     * @param properties MQ 配置属性
     * @return ConnectionFactory
     */
    @Bean
    public ConnectionFactory connectionFactory(RabbitMqProperties properties) {
        CachingConnectionFactory factory = new CachingConnectionFactory();
        RabbitMqProperties.RabbitConfig config = properties.getRabbitmq();
        factory.setHost(config.getHost());
        factory.setPort(config.getPort());
        factory.setUsername(config.getUsername());
        factory.setPassword(config.getPassword());
        factory.setVirtualHost(config.getVirtualHost());

        // 启用发送确认
        if (properties.getProducer().getConfirmEnabled()) {
            factory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.CORRELATED);
        }
        // 启用返回回调
        if (properties.getProducer().getReturnsEnabled()) {
            factory.setPublisherReturns(true);
        }

        log.info("初始化 RabbitMQ 连接：{}:{}", config.getHost(), config.getPort());
        return factory;
    }

    /**
     * JSON 消息转换器
     *
     * @return MessageConverter
     */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JsonMessageConverter();
    }

    /**
     * RabbitTemplate（生产者核心）
     *
     * @param connectionFactory 连接工厂
     * @param messageConverter  消息转换器
     * @param properties        MQ 配置属性
     * @return RabbitTemplate
     */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         MessageConverter messageConverter,
                                         RabbitMqProperties properties) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);

        // 设置回调
        if (properties.getProducer().getConfirmEnabled()) {
            template.setConfirmCallback(new PublisherConfirmCallback());
        }
        if (properties.getProducer().getReturnsEnabled()) {
            template.setReturnsCallback(new PublisherReturnsCallback());
            template.setMandatory(true);
        }

        return template;
    }

    /**
     * 消费者监听容器工厂
     *
     * @param connectionFactory 连接工厂
     * @param messageConverter  消息转换器
     * @param properties        MQ 配置属性
     * @return SimpleRabbitListenerContainerFactory
     */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter messageConverter,
            RabbitMqProperties properties) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);

        // 并发配置
        RabbitMqProperties.ConsumerConfig config = properties.getConsumer();
        factory.setConcurrentConsumers(config.getConcurrency());
        factory.setMaxConcurrentConsumers(config.getMaxConcurrency());
        factory.setPrefetchCount(config.getPrefetchCount());

        // 重试配置
        factory.setRetryTemplate(retryTemplate(properties));

        // 自动 ack：监听器正常返回即确认，异常交由 RetryTemplate 重试
        factory.setAcknowledgeMode(org.springframework.amqp.core.AcknowledgeMode.AUTO);

        // 重试耗尽后拒绝且不重新入队，交由死信队列处理，避免无限重试
        factory.setDefaultRequeueRejected(false);

        return factory;
    }

    /**
     * 重试模板
     *
     * @param properties MQ 配置属性
     * @return RetryTemplate
     */
    private RetryTemplate retryTemplate(RabbitMqProperties properties) {
        RabbitMqProperties.ConsumerConfig config = properties.getConsumer();

        // Spring Framework 7 的 maxRetries 不包含首次调用，这里沿用 maxAttempts 表示总尝试次数的语义
        long maxRetries = Math.max(0, config.getMaxAttempts() - 1);
        RetryPolicy retryPolicy = RetryPolicy.builder()
            .maxRetries(maxRetries)
            .delay(Duration.ofMillis(config.getInitialInterval()))
            .multiplier(config.getMultiplier())
            .maxDelay(Duration.ofMillis(config.getMaxInterval()))
            .build();
        return new RetryTemplate(retryPolicy);
    }

    /**
     * 幂等处理器
     *
     * @param properties MQ 配置属性
     * @return IdempotentMessageHandler
     */
    @Bean
    @ConditionalOnProperty(prefix = "mq.idempotent", name = "enabled", havingValue = "true", matchIfMissing = true)
    public IdempotentMessageHandler idempotentMessageHandler(RabbitMqProperties properties) {
        return new IdempotentMessageHandler(properties);
    }

    /**
     * MQ 生产者工具类
     *
     * @param rabbitTemplate RabbitTemplate
     * @return MqProducer
     */
    @Bean
    public MqProducer mqProducer(RabbitTemplate rabbitTemplate) {
        return new MqProducer(rabbitTemplate);
    }
}
