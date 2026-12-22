package cn.axdxa.common.core.service.ai;

import lombok.Getter;
import lombok.Setter;

import java.io.Serial;

/**
 * 智能体调用异常（携带稳定的机器可读错误码）
 *
 * <p>不使用 ServiceException 是因为其被声明为 final；该异常由业务运行时、管理端调试与对外
 * HTTP 控制器各自按错误码处理，不直接交给全局异常处理器。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Getter
public class AiAgentInvokeException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 机器可读错误码
     */
    private final AiAgentErrorCode errorCode;

    /**
     * 对应的运行记录ID（可能为空，例如入参校验失败尚未落运行记录）
     */
    @Setter
    private String runId;

    /**
     * 使用错误码与提示信息构造异常
     *
     * @param errorCode 错误码
     * @param message   提示信息
     */
    public AiAgentInvokeException(AiAgentErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    /**
     * 使用错误码、提示信息与原始异常构造异常
     *
     * @param errorCode 错误码
     * @param message   提示信息
     * @param cause     原始异常
     */
    public AiAgentInvokeException(AiAgentErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
