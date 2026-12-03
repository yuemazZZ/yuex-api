package cn.yuex.demo.mq.constant;

/**
 * MQ 队列、交换机、路由键常量（业务资源统一以 amqp- 开头）
 *
 * @author yuex
 */
public interface AmqpMqConstants {

    /** 示例交换机 */
    String AMQP_DEMO_EXCHANGE = "amqp-demo-exchange";

    /** 示例队列 */
    String AMQP_DEMO_QUEUE = "amqp-demo-queue";

    /** 示例路由键 */
    String AMQP_DEMO_ROUTING_KEY = "amqp-demo-routing-key";

    /** 示例延迟交换机（MqProducer.sendDelayed 会在最终交换机名前自动加 delay. 前缀） */
    String AMQP_DEMO_DELAY_EXCHANGE = "delay.amqp-demo-exchange";

    /** 示例延迟队列（TTL 到期后死信转发到 amqp-demo-exchange） */
    String AMQP_DEMO_DELAY_QUEUE = "amqp-demo-delay-queue";

    /** 示例死信交换机（消费失败重试耗尽后消息被投递到这里） */
    String AMQP_DEMO_DLX_EXCHANGE = "amqp-demo-dlx-exchange";

    /** 示例死信队列（接收重试耗尽后的失败消息） */
    String AMQP_DEMO_DLX_QUEUE = "amqp-demo-dlx-queue";
}
