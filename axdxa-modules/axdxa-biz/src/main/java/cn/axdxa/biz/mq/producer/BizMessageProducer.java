package cn.axdxa.biz.mq.producer;

import cn.hutool.core.collection.CollUtil;
import cn.axdxa.biz.mq.constant.BizMessageMqConstants;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.mq.core.MqProducer;
import cn.axdxa.system.domain.SysMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Collection;

/**
 * 消息通知生产者
 * <p>业务代码注入本类发送站内信，消息经 MQ 异步落库 sys_message 并实时推送 SSE。
 * 多接收人场景由本类展开为「一个接收人一条 MQ 消息」，使每个接收人的消费失败可以独立重试，
 * 不会因其中一人异常而重复落库其余接收人的消息</p>
 *
 * <p>⚠️ 本 Bean 仅在 mq.enabled=true 时注册。请在业务流程中按需注入，不要声明为必需依赖，
 * 否则在 MQ 关闭的环境（如本地默认配置）下会因找不到 Bean 而启动失败</p>
 *
 * <p>使用示例：</p>
 * <pre>{@code
 * // 单接收人
 * SysMessage message = new SysMessage();
 * message.setReceiveUserId(userId);
 * message.setTitle("承包商资质到期提醒");
 * message.setContent("您管理的承包商「XX建筑有限公司」资质将于 2026-09-30 到期，请及时处理续期。");
 * message.setBusinessType("1");
 * message.setBusinessId("C20260908001");
 * message.setPcUrl("/contractor/detail");
 * bizMessageProducer.send(message);
 *
 * // 多接收人（同一份通知发给多个审批人）
 * bizMessageProducer.send(message, List.of(userId1, userId2));
 *
 * // 延迟发送（如 30 分钟后提醒）
 * bizMessageProducer.sendDelayed(message, 30000L);
 * }</pre>
 *
 * @author axdxa
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "mq", name = "enabled", havingValue = "true")
public class BizMessageProducer {

    private final MqProducer mqProducer;

    /**
     * 发送消息通知（接收人取实体 receiveUserId）
     *
     * @param message 消息通知
     */
    public void send(SysMessage message) {
        if (message.getReceiveUserId() == null) {
            throw new ServiceException("消息接收人不能为空");
        }
        mqProducer.send(BizMessageMqConstants.BIZ_MESSAGE_EXCHANGE, BizMessageMqConstants.BIZ_MESSAGE_ROUTING_KEY, message);
    }

    /**
     * 发送消息通知给多个接收人
     * <p>模板中的 receiveUserId 会被忽略，按接收人列表逐个展开为独立 MQ 消息</p>
     *
     * @param template       消息通知模板（标题/正文/业务信息等）
     * @param receiveUserIds 接收人ID列表
     */
    public void send(SysMessage template, Collection<Long> receiveUserIds) {
        if (CollUtil.isEmpty(receiveUserIds)) {
            throw new ServiceException("消息接收人不能为空");
        }
        // 按接收人展开：每个接收人一条独立消息，便于按人重试与幂等
        receiveUserIds.forEach(receiveUserId -> send(copyFor(template, receiveUserId)));
    }

    /**
     * 发送延迟消息通知（接收人取实体 receiveUserId）
     *
     * @param message 消息通知
     * @param delayMs 延迟时间（毫秒）
     */
    public void sendDelayed(SysMessage message, long delayMs) {
        if (message.getReceiveUserId() == null) {
            throw new ServiceException("消息接收人不能为空");
        }
        mqProducer.sendDelayed(BizMessageMqConstants.BIZ_MESSAGE_EXCHANGE, BizMessageMqConstants.BIZ_MESSAGE_ROUTING_KEY, message, delayMs);
    }

    /**
     * 复制消息模板并指定接收人
     * <p>只复制通知内容字段，不带主键与审计字段，保证 MQ 消息体干净、落库时由数据库重新生成主键</p>
     *
     * @param template      消息模板
     * @param receiveUserId 接收人ID
     * @return 新的消息通知
     */
    private SysMessage copyFor(SysMessage template, Long receiveUserId) {
        SysMessage message = new SysMessage();
        message.setReceiveUserId(receiveUserId);
        message.setTitle(template.getTitle());
        message.setContent(template.getContent());
        message.setMessageType(template.getMessageType());
        message.setBusinessType(template.getBusinessType());
        message.setBusinessId(template.getBusinessId());
        message.setFlowTaskId(template.getFlowTaskId());
        message.setPcUrl(template.getPcUrl());
        message.setAppUrl(template.getAppUrl());
        message.setReadFlag(template.getReadFlag());
        return message;
    }
}
