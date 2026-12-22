package cn.axdxa.biz.ai.agent.domain.dto;

import cn.axdxa.common.core.service.ai.AiAgentInvokeResult;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 对外 HTTP 调用响应信封（不复用 R，保证 success 与 HTTP 状态一致且 errorCode 稳定）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AiAgentOpenResponse implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 是否成功 */
    private Boolean success;

    /** 运行记录ID */
    private String runId;

    /** 成功时的调用结果 */
    private AiAgentInvokeResult data;

    /** 失败时的机器可读错误码 */
    private String errorCode;

    /** 失败时的人读提示 */
    private String message;

    /**
     * 构造成功响应
     *
     * @param result 调用结果
     * @return 响应信封
     */
    public static AiAgentOpenResponse success(AiAgentInvokeResult result) {
        return AiAgentOpenResponse.builder()
            .success(true)
            .runId(result == null ? null : result.getRunId())
            .data(result)
            .build();
    }

    /**
     * 构造失败响应
     *
     * @param errorCode 错误码
     * @param message   提示信息
     * @param runId     运行记录ID（可空）
     * @return 响应信封
     */
    public static AiAgentOpenResponse fail(String errorCode, String message, String runId) {
        return AiAgentOpenResponse.builder()
            .success(false)
            .runId(runId)
            .errorCode(errorCode)
            .message(message)
            .build();
    }
}
