package cn.yuex.demo.mq.producer;

import cn.yuex.common.mq.core.MqProducer;
import cn.yuex.demo.mq.constant.AmqpMqConstants;
import cn.yuex.demo.mq.domain.AmqpDemoMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * MQ 示例生产者
 * <p>业务代码中注入本类（或直接注入 MqProducer / 使用 MqUtils 静态方法）发送消息</p>
 *
 * @author yuex
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "mq", name = "enabled", havingValue = "true")
public class AmqpDemoProducer {

    private final MqProducer mqProducer;

    /**
     * 发送普通消息
     *
     * @param message 消息内容
     */
    public void sendMessage(AmqpDemoMessage message) {
        mqProducer.send(AmqpMqConstants.AMQP_DEMO_EXCHANGE, AmqpMqConstants.AMQP_DEMO_ROUTING_KEY, message);
    }

    /**
     * 发送延迟消息
     *
     * @param message 消息内容
     * @param delayMs 延迟时间（毫秒）
     */
    public void sendDelayedMessage(AmqpDemoMessage message, long delayMs) {
        mqProducer.sendDelayed(AmqpMqConstants.AMQP_DEMO_EXCHANGE, AmqpMqConstants.AMQP_DEMO_ROUTING_KEY, message, delayMs);
    }
}
