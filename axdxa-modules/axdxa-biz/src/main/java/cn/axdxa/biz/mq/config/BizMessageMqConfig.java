package cn.axdxa.biz.mq.config;

import cn.axdxa.biz.mq.constant.BizMessageMqConstants;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 消息通知 MQ 队列、交换机、绑定关系声明
 * <p>仅在 mq.enabled=true 时生效；消费失败重试耗尽后消息进入死信队列，
 * 延迟消息依赖 delay.amqp-biz-message-exchange + TTL 死信队列实现</p>
 *
 * @author axdxa
 */
@Configuration
@ConditionalOnProperty(prefix = "mq", name = "enabled", havingValue = "true")
public class BizMessageMqConfig {

    /**
     * 消息通知交换机（直连，最终消费）
     */
    @Bean
    public DirectExchange bizMessageExchange() {
        return new DirectExchange(BizMessageMqConstants.BIZ_MESSAGE_EXCHANGE, true, false);
    }

    /**
     * 消息通知队列
     * <p>设置死信交换机：消费失败重试耗尽后，消息被投递到 amqp-biz-message-dlx-exchange</p>
     */
    @Bean
    public Queue bizMessageQueue() {
        return QueueBuilder.durable(BizMessageMqConstants.BIZ_MESSAGE_QUEUE)
            .deadLetterExchange(BizMessageMqConstants.BIZ_MESSAGE_DLX_EXCHANGE)
            .deadLetterRoutingKey(BizMessageMqConstants.BIZ_MESSAGE_ROUTING_KEY)
            .build();
    }

    /**
     * 消息通知队列绑定交换机
     */
    @Bean
    public Binding bizMessageBinding(DirectExchange bizMessageExchange, Queue bizMessageQueue) {
        return BindingBuilder.bind(bizMessageQueue).to(bizMessageExchange).with(BizMessageMqConstants.BIZ_MESSAGE_ROUTING_KEY);
    }

    /**
     * 消息通知延迟交换机（接收 MqProducer.sendDelayed 发来的消息）
     */
    @Bean
    public DirectExchange bizMessageDelayExchange() {
        return new DirectExchange(BizMessageMqConstants.BIZ_MESSAGE_DELAY_EXCHANGE, true, false);
    }

    /**
     * 消息通知延迟队列（消息 TTL 到期后死信转发到 amqp-biz-message-exchange）
     */
    @Bean
    public Queue bizMessageDelayQueue() {
        return QueueBuilder.durable(BizMessageMqConstants.BIZ_MESSAGE_DELAY_QUEUE)
            .deadLetterExchange(BizMessageMqConstants.BIZ_MESSAGE_EXCHANGE)
            .deadLetterRoutingKey(BizMessageMqConstants.BIZ_MESSAGE_ROUTING_KEY)
            .build();
    }

    /**
     * 消息通知延迟队列绑定延迟交换机
     */
    @Bean
    public Binding bizMessageDelayBinding(DirectExchange bizMessageDelayExchange, Queue bizMessageDelayQueue) {
        return BindingBuilder.bind(bizMessageDelayQueue).to(bizMessageDelayExchange).with(BizMessageMqConstants.BIZ_MESSAGE_ROUTING_KEY);
    }

    /**
     * 消息通知死信交换机（直连，接收重试耗尽后的失败消息）
     */
    @Bean
    public DirectExchange bizMessageDlxExchange() {
        return new DirectExchange(BizMessageMqConstants.BIZ_MESSAGE_DLX_EXCHANGE, true, false);
    }

    /**
     * 消息通知死信队列
     */
    @Bean
    public Queue bizMessageDlxQueue() {
        return QueueBuilder.durable(BizMessageMqConstants.BIZ_MESSAGE_DLX_QUEUE).build();
    }

    /**
     * 消息通知死信队列绑定死信交换机
     */
    @Bean
    public Binding bizMessageDlxBinding(DirectExchange bizMessageDlxExchange, Queue bizMessageDlxQueue) {
        return BindingBuilder.bind(bizMessageDlxQueue).to(bizMessageDlxExchange).with(BizMessageMqConstants.BIZ_MESSAGE_ROUTING_KEY);
    }
}
