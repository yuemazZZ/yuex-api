package cn.yuex.ai.client;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 发给大模型的一条消息（OpenAI 兼容协议的 messages 元素）
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LlmMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 角色（system / user / assistant）
     */
    private String role;

    /**
     * 内容
     */
    private String content;

}
