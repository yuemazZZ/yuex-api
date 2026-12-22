package cn.axdxa.biz.ai.agent.domain.dto;

import cn.axdxa.biz.ai.agent.domain.vo.AiAgentTaskView;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 外部异步调用任务接口响应信封（success + data，或 errorCode + message）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AiAgentTaskOpenResponse implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 是否成功 */
    private Boolean success;

    /** 任务视图 */
    private AiAgentTaskView data;

    /** 错误码 */
    private String errorCode;

    /** 错误信息 */
    private String message;

    /**
     * 成功响应
     *
     * @param view 任务视图
     * @return 响应
     */
    public static AiAgentTaskOpenResponse success(AiAgentTaskView view) {
        return AiAgentTaskOpenResponse.builder().success(true).data(view).build();
    }

    /**
     * 失败响应
     *
     * @param errorCode 错误码
     * @param message   错误信息
     * @return 响应
     */
    public static AiAgentTaskOpenResponse fail(String errorCode, String message) {
        return AiAgentTaskOpenResponse.builder().success(false).errorCode(errorCode).message(message).build();
    }
}
