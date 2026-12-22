package cn.axdxa.common.core.service.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 智能体调用 token 用量（供应商返回才有）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiAgentUsage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 输入 token 数
     */
    private Integer promptTokens;

    /**
     * 输出 token 数
     */
    private Integer completionTokens;

    /**
     * 合计 token 数
     */
    private Integer totalTokens;
}
