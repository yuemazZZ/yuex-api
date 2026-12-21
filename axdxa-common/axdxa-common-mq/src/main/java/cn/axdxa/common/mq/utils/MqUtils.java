package cn.axdxa.common.mq.utils;

import cn.axdxa.common.core.utils.SpringUtils;
import cn.axdxa.common.mq.core.MqProducer;

/**
 * MQ 工具类（静态方法，便于非 Spring Bean 调用）
 *
 * @author axdxa
 */
public class MqUtils {

    private MqUtils() {
        throw new UnsupportedOperationException("工具类不支持实例化");
    }

    /**
     * 获取 MqProducer 实例
     * <p>注意：仅在 mq.enabled=true 时 MqProducer 才会注册为 Bean，否则调用将抛出异常</p>
     *
     * @return MqProducer
     */
    public static MqProducer getProducer() {
        return SpringUtils.getBean(MqProducer.class);
    }

    /**
     * 发送消息
     *
     * @param exchange   交换机名称
     * @param routingKey 路由键
     * @param message    消息内容
     */
    public static void send(String exchange, String routingKey, Object message) {
        getProducer().send(exchange, routingKey, message);
    }

    /**
     * 发送延迟消息
     *
     * @param exchange   死信交换机（最终消费的交换机）
     * @param routingKey 死信路由键（最终消费的路由键）
     * @param message    消息内容
     * @param delayMs    延迟时间（毫秒）
     */
    public static void sendDelayed(String exchange, String routingKey, Object message, long delayMs) {
        getProducer().sendDelayed(exchange, routingKey, message, delayMs);
    }
}
