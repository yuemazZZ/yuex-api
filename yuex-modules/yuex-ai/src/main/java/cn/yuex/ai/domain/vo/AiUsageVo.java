package cn.yuex.ai.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI token 用量视图对象
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
public class AiUsageVo implements Serializable {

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
     * 总 token 数
     */
    private Integer totalTokens;

}
