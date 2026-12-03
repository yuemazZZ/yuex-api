package cn.yuex.demo.mq.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * MQ 示例消息体
 *
 * @author yuex
 */
@Data
public class AmqpDemoMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 业务 ID */
    private Long bizId;

    /** 业务类型 */
    private String bizType;

    /** 消息内容 */
    private String content;

    /** 是否模拟消费失败（true 时消费者抛异常，用于演示重试与死信） */
    private Boolean fail = false;
}
