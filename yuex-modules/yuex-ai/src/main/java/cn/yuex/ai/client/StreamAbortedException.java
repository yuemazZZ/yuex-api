package cn.yuex.ai.client;

import java.io.Serial;

/**
 * 流式输出中断异常
 *
 * <p>前端主动断开 SSE 连接时抛出：此时模型还在吐字，但客户端已经不需要了。
 * 单独建异常是为了让 {@link OpenAiCompatibleClient} 能区分「客户端断开」与「模型调用失败」：
 * 前者保留已生成内容并标记 {@code aborted}，后者按失败处理。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
public class StreamAbortedException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 构造中断异常
     *
     * @param message 中断原因
     */
    public StreamAbortedException(String message) {
        super(message);
    }

}
