package cn.axdxa.common.core.service.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 智能体调用成功结果
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiAgentInvokeResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 运行记录ID（字符串形式，避免前端精度丢失）
     */
    private String runId;

    /**
     * 智能体编码
     */
    private String agentCode;

    /**
     * 本次实际使用的智能体版本号
     */
    private Integer versionNo;

    /**
     * 模型返回的原始文本（JSON 模式也是原始文本）
     */
    private String text;

    /**
     * 结构化结果（仅 JSON 输出模式有值）
     */
    private Map<String, Object> data;

    /**
     * 本次实际使用的模型编码
     */
    private String modelCode;

    /**
     * token 用量（供应商未返回时为空）
     */
    private AiAgentUsage usage;

    /**
     * 模型结束原因
     */
    private String finishReason;

    /**
     * 端到端耗时（毫秒）
     */
    private Long durationMs;
}
