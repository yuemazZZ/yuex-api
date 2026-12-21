package cn.axdxa.biz.mq.consumer;

import cn.axdxa.biz.mq.constant.BizMessageMqConstants;
import cn.axdxa.common.json.utils.JsonUtils;
import cn.axdxa.system.domain.SysMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 消息通知死信消费者
 * <p>监听死信队列，接收消费失败重试耗尽后被丢弃的消息，用于记录或告警。
 * 站内信未落库时接收人不会收到 SSE 推送，需在此人工介入补发</p>
 *
 * @author axdxa
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "mq", name = "enabled", havingValue = "true")
public class BizMessageDlxConsumer {

    /**
     * 监听死信队列，记录进入死信的消息通知
     *
     * @param message 原始消息
     */
    @RabbitListener(queues = BizMessageMqConstants.BIZ_MESSAGE_DLX_QUEUE)
    public void onDeadLetter(Message message) {
        SysMessage payload = JsonUtils.parseObject(message.getBody(), SysMessage.class);
        log.error("消息通知进入死信队列：msgId={}, receiveUserId={}, title={}",
            message.getMessageProperties().getMessageId(), payload.getReceiveUserId(), payload.getTitle());
        // TODO 在此记录失败日志、发送告警或落库人工介入（站内信未落库，需补发）
    }
}
