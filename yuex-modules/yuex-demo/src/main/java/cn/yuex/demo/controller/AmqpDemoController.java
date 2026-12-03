package cn.yuex.demo.controller;

import cn.yuex.common.core.domain.R;
import cn.yuex.demo.mq.domain.AmqpDemoMessage;
import cn.yuex.demo.mq.producer.AmqpDemoProducer;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * RabbitMQ 消息队列 演示案例
 *
 * @author yuex
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/demo/mq")
@ConditionalOnProperty(prefix = "mq", name = "enabled", havingValue = "true")
public class AmqpDemoController {

    private final AmqpDemoProducer amqpDemoProducer;

    /**
     * 发送普通消息
     *
     * @param content 消息内容
     * @param bizType 业务类型
     */
    @GetMapping("/send")
    public R<Void> send(String content, String bizType) {
        AmqpDemoMessage message = new AmqpDemoMessage();
        message.setContent(content);
        message.setBizType(bizType);
        amqpDemoProducer.sendMessage(message);
        return R.ok("发送成功");
    }

    /**
     * 发送延迟消息
     *
     * @param content 消息内容
     * @param delayMs 延迟时间（毫秒）
     */
    @GetMapping("/sendDelayed")
    public R<Void> sendDelayed(String content, long delayMs) {
        AmqpDemoMessage message = new AmqpDemoMessage();
        message.setContent(content);
        amqpDemoProducer.sendDelayedMessage(message, delayMs);
        return R.ok("发送成功");
    }

    /**
     * 发送会消费失败的消息（用于演示重试与死信队列）
     *
     * @param content 消息内容
     */
    @GetMapping("/sendFail")
    public R<Void> sendFail(String content) {
        AmqpDemoMessage message = new AmqpDemoMessage();
        message.setContent(content);
        message.setFail(true);
        amqpDemoProducer.sendMessage(message);
        return R.ok("发送成功，消费将失败并进入死信队列");
    }
}
