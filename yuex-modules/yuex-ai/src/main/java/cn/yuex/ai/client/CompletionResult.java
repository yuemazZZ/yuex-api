package cn.yuex.ai.client;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 一次模型调用的结果
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
public class CompletionResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 回答内容（流式中断时为已生成的部分内容）
     */
    private String content;

    /**
     * 输入 token 数
     */
    private Integer promptTokens;

    /**
     * 输出 token 数
     */
    private Integer completionTokens;

    /**
     * 总 token 数
     */
    private Integer totalTokens;

    /**
     * 结束原因（stop / length 等）
     */
    private String finishReason;

    /**
     * 是否因客户端断开而中断（true 表示内容不完整）
     */
    private boolean aborted;

}
