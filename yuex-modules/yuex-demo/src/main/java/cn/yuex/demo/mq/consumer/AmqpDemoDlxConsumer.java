package cn.yuex.demo.mq.consumer;

import cn.yuex.common.json.utils.JsonUtils;
import cn.yuex.demo.mq.constant.AmqpMqConstants;
import cn.yuex.demo.mq.domain.AmqpDemoMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * MQ 示例死信消费者
 * <p>监听死信队列，接收消费失败重试耗尽后被丢弃的消息，用于记录或告警</p>
 *
 * @author yuex
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "mq", name = "enabled", havingValue = "true")
public class AmqpDemoDlxConsumer {

    /**
     * 监听死信队列，记录进入死信的消息
     *
     * @param message 原始消息
     */
    @RabbitListener(queues = AmqpMqConstants.AMQP_DEMO_DLX_QUEUE)
    public void onDeadLetter(Message message) {
        AmqpDemoMessage payload = JsonUtils.parseObject(message.getBody(), AmqpDemoMessage.class);
        log.error("进入死信队列的消息：msgId={}, content={}", message.getMessageProperties().getMessageId(), payload.getContent());
        // 在此记录失败日志、发送告警或落库人工介入
    }
}
