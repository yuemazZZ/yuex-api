package cn.axdxa.common.mq.core;

import cn.axdxa.common.json.utils.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * MQ 消费者基类
 * <p>子类继承后通过 @RabbitListener 注解监听队列，业务处理异常向上抛出交由容器 RetryTemplate 自动重试</p>
 *
 * @author axdxa
 */
@Slf4j
public abstract class AbstractMqConsumer<T> {

    @Autowired(required = false)
    private IdempotentMessageHandler idempotentHandler;

    /**
     * 消息处理入口（子类调用）
     *
     * @param message 原始消息
     * @param clazz   消息类型
     * @throws Exception 业务处理异常（交由容器 RetryTemplate 重试）
     */
    protected void handleMessage(Message message, Class<T> clazz) throws Exception {
        String msgId = message.getMessageProperties().getMessageId();

        // 幂等检查：已消费过则直接跳过（消息重复投递场景）
        if (idempotentHandler != null && idempotentHandler.isConsumed(msgId)) {
            log.warn("消息已消费（幂等拦截）：msgId={}", msgId);
            return;
        }

        // 反序列化
        T payload = JsonUtils.parseObject(message.getBody(), clazz);

        try {
            // 业务处理（异常向上抛出，交由容器 RetryTemplate 自动重试）
            process(payload, message);
        } catch (Exception e) {
            log.error("消费消息失败（交由容器重试）：msgId={}", msgId, e);
            throw e;
        }

        // 处理成功后标记已消费，用于后续重复投递的幂等去重
        if (idempotentHandler != null) {
            idempotentHandler.markConsumed(msgId);
        }

        log.info("消费消息成功：msgId={}, payload={}", msgId, payload);
    }

    /**
     * 业务处理方法（子类实现）
     *
     * @param payload 消息内容
     * @param message 原始消息（可获取 headers 等）
     * @throws Exception 处理异常
     */
    protected abstract void process(T payload, Message message) throws Exception;
}
