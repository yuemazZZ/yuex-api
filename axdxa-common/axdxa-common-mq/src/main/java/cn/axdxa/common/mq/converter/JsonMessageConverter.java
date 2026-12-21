package cn.axdxa.common.mq.converter;

import cn.axdxa.common.json.utils.JsonUtils;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.amqp.support.converter.MessageConverter;

import java.nio.charset.StandardCharsets;

/**
 * JSON 消息转换器
 *
 * @author axdxa
 */
public class JsonMessageConverter implements MessageConverter {

    @Override
    public Message toMessage(Object object, MessageProperties messageProperties) throws MessageConversionException {
        messageProperties.setContentType("application/json");
        messageProperties.setContentEncoding("UTF-8");
        byte[] bytes = JsonUtils.toJsonString(object).getBytes(StandardCharsets.UTF_8);
        return new Message(bytes, messageProperties);
    }

    @Override
    public Object fromMessage(Message message) throws MessageConversionException {
        // 由消费者显式指定类型反序列化，这里返回原始字节
        return message.getBody();
    }
}
