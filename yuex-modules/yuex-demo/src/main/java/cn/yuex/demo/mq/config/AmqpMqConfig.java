package cn.yuex.demo.mq.config;

import cn.yuex.demo.mq.constant.AmqpMqConstants;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MQ 队列、交换机、绑定关系声明示例
 * <p>仅在 mq.enabled=true 时生效，业务队列可参照此配置扩展</p>
 *
 * @author yuex
 */
@Configuration
@ConditionalOnProperty(prefix = "mq", name = "enabled", havingValue = "true")
public class AmqpMqConfig {

    /**
     * 示例交换机（直连，最终消费）
     */
    @Bean
    public DirectExchange amqpDemoExchange() {
        return new DirectExchange(AmqpMqConstants.AMQP_DEMO_EXCHANGE, true, false);
    }

    /**
     * 示例队列
     * <p>设置死信交换机：消费失败重试耗尽后，消息被投递到 amqp-demo-dlx-exchange</p>
     */
    @Bean
    public Queue amqpDemoQueue() {
        return QueueBuilder.durable(AmqpMqConstants.AMQP_DEMO_QUEUE)
            .deadLetterExchange(AmqpMqConstants.AMQP_DEMO_DLX_EXCHANGE)
            .deadLetterRoutingKey(AmqpMqConstants.AMQP_DEMO_ROUTING_KEY)
            .build();
    }

    /**
     * 示例队列绑定交换机
     */
    @Bean
    public Binding amqpDemoBinding(DirectExchange amqpDemoExchange, Queue amqpDemoQueue) {
        return BindingBuilder.bind(amqpDemoQueue).to(amqpDemoExchange).with(AmqpMqConstants.AMQP_DEMO_ROUTING_KEY);
    }

    /**
     * 示例延迟交换机（接收 MqProducer.sendDelayed 发来的消息）
     */
    @Bean
    public DirectExchange amqpDemoDelayExchange() {
        return new DirectExchange(AmqpMqConstants.AMQP_DEMO_DELAY_EXCHANGE, true, false);
    }

    /**
     * 示例延迟队列（消息 TTL 到期后死信转发到 amqp-demo-exchange）
     */
    @Bean
    public Queue amqpDemoDelayQueue() {
        return QueueBuilder.durable(AmqpMqConstants.AMQP_DEMO_DELAY_QUEUE)
            .deadLetterExchange(AmqpMqConstants.AMQP_DEMO_EXCHANGE)
            .deadLetterRoutingKey(AmqpMqConstants.AMQP_DEMO_ROUTING_KEY)
            .build();
    }

    /**
     * 示例延迟队列绑定延迟交换机
     */
    @Bean
    public Binding amqpDemoDelayBinding(DirectExchange amqpDemoDelayExchange, Queue amqpDemoDelayQueue) {
        return BindingBuilder.bind(amqpDemoDelayQueue).to(amqpDemoDelayExchange).with(AmqpMqConstants.AMQP_DEMO_ROUTING_KEY);
    }

    /**
     * 示例死信交换机（直连，接收重试耗尽后的失败消息）
     */
    @Bean
    public DirectExchange amqpDemoDlxExchange() {
        return new DirectExchange(AmqpMqConstants.AMQP_DEMO_DLX_EXCHANGE, true, false);
    }

    /**
     * 示例死信队列
     */
    @Bean
    public Queue amqpDemoDlxQueue() {
        return QueueBuilder.durable(AmqpMqConstants.AMQP_DEMO_DLX_QUEUE).build();
    }

    /**
     * 示例死信队列绑定死信交换机
     */
    @Bean
    public Binding amqpDemoDlxBinding(DirectExchange amqpDemoDlxExchange, Queue amqpDemoDlxQueue) {
        return BindingBuilder.bind(amqpDemoDlxQueue).to(amqpDemoDlxExchange).with(AmqpMqConstants.AMQP_DEMO_ROUTING_KEY);
    }
}
