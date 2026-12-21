package cn.axdxa.common.mq.core;

import cn.hutool.core.util.IdUtil;
import cn.axdxa.common.mq.exception.MqException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * MQ 生产者工具类
 *
 * @author axdxa
 */
@Slf4j
@RequiredArgsConstructor
public class MqProducer {

    private final RabbitTemplate rabbitTemplate;

    /**
     * 发送消息到指定交换机和路由键
     *
     * @param exchange   交换机名称
     * @param routingKey 路由键
     * @param message    消息内容
     */
    public void send(String exchange, String routingKey, Object message) {
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, message, buildMessagePostProcessor());
            log.info("发送消息：exchange={}, routingKey={}, message={}", exchange, routingKey, message);
        } catch (Exception e) {
            log.error("发送消息失败：exchange={}, routingKey={}", exchange, routingKey, e);
            throw new MqException("发送消息失败：" + e.getMessage());
        }
    }

    /**
     * 发送延迟消息（基于 TTL + DLX）
     *
     * @param exchange   死信交换机（最终消费的交换机）
     * @param routingKey 死信路由键（最终消费的路由键）
     * @param message    消息内容
     * @param delayMs    延迟时间（毫秒）
     */
    public void sendDelayed(String exchange, String routingKey, Object message, long delayMs) {
        try {
            // 发送到延迟队列，TTL 到期后自动转发到死信交换机
            MessagePostProcessor processor = msg -> {
                msg.getMessageProperties().setExpiration(String.valueOf(delayMs));
                msg.getMessageProperties().setMessageId(IdUtil.fastSimpleUUID());
                return msg;
            };
            // 业务需自行创建 delay.exchange 和绑定关系
            String delayExchange = "delay." + exchange;
            rabbitTemplate.convertAndSend(delayExchange, routingKey, message, processor);
            log.info("发送延迟消息：delayMs={}, exchange={}, routingKey={}", delayMs, exchange, routingKey);
        } catch (Exception e) {
            log.error("发送延迟消息失败：exchange={}, routingKey={}", exchange, routingKey, e);
            throw new MqException("发送延迟消息失败：" + e.getMessage());
        }
    }

    /**
     * 构建消息后置处理器（生成消息唯一 ID，供消费端幂等去重）
     *
     * @return MessagePostProcessor
     */
    private MessagePostProcessor buildMessagePostProcessor() {
        return msg -> {
            // 生成消息唯一 ID，用于消费端幂等去重
            msg.getMessageProperties().setMessageId(IdUtil.fastSimpleUUID());
            return msg;
        };
    }

    /**
     * 获取原始 RabbitTemplate（高级用法）
     *
     * @return RabbitTemplate
     */
    public RabbitTemplate getRabbitTemplate() {
        return rabbitTemplate;
    }
}
