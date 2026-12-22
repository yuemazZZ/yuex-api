package cn.axdxa.biz.ai.gateway;

import lombok.Builder;
import lombok.Data;

/**
 * 一次模型对话调用的结果
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
public class AiChatResult {

    /** 模型输出文本 */
    private String text;

    /** 输入 token 数 */
    private Integer promptTokens;

    /** 输出 token 数 */
    private Integer completionTokens;

    /** 合计 token 数 */
    private Integer totalTokens;

    /** 结束原因 */
    private String finishReason;
}
