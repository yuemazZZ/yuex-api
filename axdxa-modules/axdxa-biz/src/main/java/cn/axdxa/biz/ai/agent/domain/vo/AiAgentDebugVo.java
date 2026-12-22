package cn.axdxa.biz.ai.agent.domain.vo;

import cn.axdxa.common.core.service.ai.AiAgentUsage;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 智能体草稿调试结果（失败也以 200 返回本对象，由 success / errorCode 表达）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiAgentDebugVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 是否成功 */
    private Boolean success;

    /** 运行记录ID */
    private String runId;

    /** 模型返回的原始文本 */
    private String text;

    /** JSON 结构化结果 */
    private Map<String, Object> data;

    /** 实际使用的模型编码 */
    private String modelCode;

    /** token 用量 */
    private AiAgentUsage usage;

    /** 耗时（毫秒） */
    private Long durationMs;

    /** 结束原因 */
    private String finishReason;

    /** 实际使用的草稿版本号 */
    private Integer versionNo;

    /** 失败时的错误码 */
    private String errorCode;

    /** 失败时的提示信息 */
    private String message;
}
