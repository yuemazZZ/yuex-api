package cn.yuex.demo.mq.consumer;

import cn.yuex.common.mq.core.AbstractMqConsumer;
import cn.yuex.demo.mq.constant.AmqpMqConstants;
import cn.yuex.demo.mq.domain.AmqpDemoMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * MQ 示例消费者
 * <p>业务处理异常抛出后由容器 RetryTemplate 自动重试，重试耗尽后进入死信队列</p>
 *
 * @author yuex
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "mq", name = "enabled", havingValue = "true")
public class AmqpDemoConsumer extends AbstractMqConsumer<AmqpDemoMessage> {

    /**
     * 监听示例队列
     *
     * @param message 原始消息
     * @throws Exception 业务处理异常（交由容器重试）
     */
    @RabbitListener(queues = AmqpMqConstants.AMQP_DEMO_QUEUE)
    public void onMessage(Message message) throws Exception {
        handleMessage(message, AmqpDemoMessage.class);
    }

    /**
     * 业务处理逻辑
     *
     * @param payload 消息内容
     * @param message 原始消息
     */
    @Override
    protected void process(AmqpDemoMessage payload, Message message) {
        log.info("处理示例业务消息：bizId={}, bizType={}, content={}", payload.getBizId(), payload.getBizType(), payload.getContent());
        // 模拟消费失败：抛出异常触发容器重试，重试耗尽后消息进入死信队列
        if (Boolean.TRUE.equals(payload.getFail())) {
            throw new RuntimeException("模拟消费失败：content=" + payload.getContent());
        }
    }
}
