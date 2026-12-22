package cn.axdxa.common.core.service.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 智能体流式调用事件（delta 增量文本 / done 最终结果 / error 错误）
 *
 * <p>流式调用的约定：</p>
 * <ul>
 *     <li>先收到若干 {@code delta} 事件（携带本次新增的文本片段 {@code text}），随后是且仅是一个 {@code done}
 *     或 {@code error} 事件，之后流结束；</li>
 *     <li>{@code done} 携带完整文本、JSON 模式下的结构化数据 {@code data}、实际模型、用量、耗时与 {@code runId}；</li>
 *     <li>JSON 输出模式下，增量文本是模型原始片段（可能是未闭合的 JSON），是否可用以 {@code done} 的校验结果为准。</li>
 * </ul>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiAgentStreamEvent implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 事件类型（delta / done / error） */
    private String type;

    /** 增量文本（仅 delta） */
    private String text;

    /** 最终完整结果（仅 done） */
    private AiAgentInvokeResult result;

    /** 错误码（仅 error，取值见 AiAgentErrorCode 名称） */
    private String errorCode;

    /** 错误提示（仅 error） */
    private String message;

    /** 运行记录ID（done / error 时可能携带） */
    private String runId;

    /**
     * 构造增量文本事件
     *
     * @param text 本次新增文本片段
     * @return delta 事件
     */
    public static AiAgentStreamEvent delta(String text) {
        return AiAgentStreamEvent.builder().type("delta").text(text).build();
    }

    /**
     * 构造最终结果事件
     *
     * @param result 最终结果
     * @return done 事件
     */
    public static AiAgentStreamEvent done(AiAgentInvokeResult result) {
        return AiAgentStreamEvent.builder().type("done").result(result).runId(result.getRunId()).build();
    }

    /**
     * 构造错误事件
     *
     * @param errorCode 错误码
     * @param message   错误提示
     * @param runId     运行记录ID（可空）
     * @return error 事件
     */
    public static AiAgentStreamEvent error(AiAgentErrorCode errorCode, String message, String runId) {
        return AiAgentStreamEvent.builder()
            .type("error")
            .errorCode(errorCode == null ? AiAgentErrorCode.AGENT_INTERNAL_ERROR.name() : errorCode.name())
            .message(message)
            .runId(runId)
            .build();
    }

    /**
     * 判断是否最终结果事件
     *
     * @return 是否 done
     */
    public boolean isDone() {
        return "done".equals(type);
    }

    /**
     * 判断是否错误事件
     *
     * @return 是否 error
     */
    public boolean isError() {
        return "error".equals(type);
    }
}
