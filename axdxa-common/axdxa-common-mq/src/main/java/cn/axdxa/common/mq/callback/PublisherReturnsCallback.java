package cn.axdxa.common.mq.callback;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * 生产者返回回调（消息无法路由到队列时触发）
 *
 * @author axdxa
 */
@Slf4j
public class PublisherReturnsCallback implements RabbitTemplate.ReturnsCallback {

    @Override
    public void returnedMessage(ReturnedMessage returned) {
        log.error("消息无法路由到队列：exchange={}, routingKey={}, replyCode={}, replyText={}, message={}",
            returned.getExchange(),
            returned.getRoutingKey(),
            returned.getReplyCode(),
            returned.getReplyText(),
            returned.getMessage());
        // TODO 根据业务需求：记录失败日志到数据库、发送告警等
    }
}
