package cn.axdxa.biz.mq.constant;

/**
 * 消息通知 MQ 队列、交换机、路由键常量（业务资源统一以 amqp- 开头）
 *
 * @author axdxa
 */
public interface BizMessageMqConstants {

    /** 消息通知交换机 */
    String BIZ_MESSAGE_EXCHANGE = "amqp-biz-message-exchange";

    /** 消息通知队列 */
    String BIZ_MESSAGE_QUEUE = "amqp-biz-message-queue";

    /** 消息通知路由键 */
    String BIZ_MESSAGE_ROUTING_KEY = "amqp-biz-message-routing-key";

    /** 消息通知延迟交换机（MqProducer.sendDelayed 会在最终交换机名前自动加 delay. 前缀） */
    String BIZ_MESSAGE_DELAY_EXCHANGE = "delay.amqp-biz-message-exchange";

    /** 消息通知延迟队列（TTL 到期后死信转发到 amqp-biz-message-exchange） */
    String BIZ_MESSAGE_DELAY_QUEUE = "amqp-biz-message-delay-queue";

    /** 消息通知死信交换机（消费失败重试耗尽后消息被投递到这里） */
    String BIZ_MESSAGE_DLX_EXCHANGE = "amqp-biz-message-dlx-exchange";

    /** 消息通知死信队列（接收重试耗尽后的失败消息） */
    String BIZ_MESSAGE_DLX_QUEUE = "amqp-biz-message-dlx-queue";
}
