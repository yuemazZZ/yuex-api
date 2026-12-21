package cn.axdxa.biz.mq.consumer;

import cn.hutool.core.bean.BeanUtil;
import cn.axdxa.biz.mq.constant.BizMessageMqConstants;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.mq.core.AbstractMqConsumer;
import cn.axdxa.common.sse.dto.SseMessageDto;
import cn.axdxa.common.sse.utils.SseMessageUtils;
import cn.axdxa.system.domain.SysMessage;
import cn.axdxa.system.domain.bo.SysMessageBo;
import cn.axdxa.system.service.ISysMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 消息通知消费者
 * <p>消费 {@link SysMessage}，先落库站内信、再向接收人推送 SSE 实时消息。
 * 业务处理异常抛出后由容器 RetryTemplate 自动重试，重试耗尽后进入死信队列</p>
 *
 * @author axdxa
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "mq", name = "enabled", havingValue = "true")
public class BizMessageConsumer extends AbstractMqConsumer<SysMessage> {

    private final ISysMessageService sysMessageService;

    /**
     * 监听消息通知队列
     *
     * @param message 原始消息
     * @throws Exception 业务处理异常（交由容器重试）
     */
    @RabbitListener(queues = BizMessageMqConstants.BIZ_MESSAGE_QUEUE)
    public void onMessage(Message message) throws Exception {
        handleMessage(message, SysMessage.class);
    }

    /**
     * 业务处理：站内信落库 + SSE 实时推送
     *
     * @param payload 消息通知
     * @param message 原始消息
     */
    @Override
    protected void process(SysMessage payload, Message message) {
        // 1. 站内信落库：调用 system 模块的消息通知 service，不直接注入 Mapper
        sysMessageService.insertByBo(BeanUtil.copyProperties(payload, SysMessageBo.class));

        // 2. SSE 实时推送：推送内容取消息正文 content，接收人不在线时静默忽略，不影响已落库的站内信
        //    走 Redis 发布订阅（publishMessage）而非本机直推（sendMessage）：多实例部署时，
        //    用户连接挂在哪个实例不确定，直推只会送达与消费者同实例的在线用户，其余连接静默丢消息；
        //    发布订阅由各实例的 SseTopicListener 各自推给连在自己身上的连接
        Long receiveUserId = payload.getReceiveUserId();
        if (receiveUserId != null && StringUtils.isNotBlank(payload.getContent())) {
            SseMessageDto sseMessage = new SseMessageDto();
            sseMessage.setMessage(payload.getContent());
            sseMessage.setUserIds(List.of(receiveUserId));
            SseMessageUtils.publishMessage(sseMessage);
            log.info("消息通知消费成功：receiveUserId={}, title={}", receiveUserId, payload.getTitle());
        } else {
            log.info("消息通知已落库（无可推送内容或接收人为空）：receiveUserId={}, title={}", receiveUserId, payload.getTitle());
        }
    }
}
