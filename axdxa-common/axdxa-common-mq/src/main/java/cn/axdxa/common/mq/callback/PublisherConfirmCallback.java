package cn.axdxa.common.mq.callback;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * 生产者确认回调（消息是否到达交换机）
 *
 * @author axdxa
 */
@Slf4j
public class PublisherConfirmCallback implements RabbitTemplate.ConfirmCallback {

    @Override
    public void confirm(CorrelationData correlationData, boolean ack, String cause) {
        if (ack) {
            log.debug("消息发送到交换机成功：correlationData={}", correlationData);
        } else {
            log.error("消息发送到交换机失败：correlationData={}, cause={}", correlationData, cause);
            // TODO 根据业务需求：记录失败日志到数据库、发送告警、重试等
        }
    }
}
