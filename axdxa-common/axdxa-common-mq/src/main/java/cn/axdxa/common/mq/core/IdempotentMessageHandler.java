package cn.axdxa.common.mq.core;

import cn.hutool.core.util.StrUtil;
import cn.axdxa.common.mq.config.properties.RabbitMqProperties;
import cn.axdxa.common.redis.utils.RedisUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;

/**
 * 消息幂等处理器（基于 Redis）
 *
 * @author axdxa
 */
@Slf4j
@RequiredArgsConstructor
public class IdempotentMessageHandler {

    private final RabbitMqProperties properties;

    /**
     * 判断消息是否已被消费过（返回 true 表示已消费，应跳过）
     *
     * @param msgId 消息 ID
     * @return 是否已消费
     */
    public boolean isConsumed(String msgId) {
        if (StrUtil.isBlank(msgId)) {
            log.warn("消息 ID 为空，跳过幂等检查");
            return false;
        }
        String key = buildKey(msgId);
        return Boolean.TRUE.equals(RedisUtils.hasKey(key));
    }

    /**
     * 标记消息已消费（仅在业务处理成功后调用）
     *
     * @param msgId 消息 ID
     */
    public void markConsumed(String msgId) {
        if (StrUtil.isBlank(msgId)) {
            return;
        }
        String key = buildKey(msgId);
        Long ttl = properties.getIdempotent().getTtl();
        // setIfAbsent = SETNX，原子标记，防止并发重复标记
        RedisUtils.setObjectIfAbsent(key, System.currentTimeMillis(), Duration.ofSeconds(ttl));
    }

    /**
     * 构建幂等 Key
     *
     * @param msgId 消息 ID
     * @return Redis key
     */
    private String buildKey(String msgId) {
        return properties.getIdempotent().getKeyPrefix() + msgId;
    }
}
