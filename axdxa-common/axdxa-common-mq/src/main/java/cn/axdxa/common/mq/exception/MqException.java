package cn.axdxa.common.mq.exception;

import java.io.Serial;

/**
 * MQ 异常类
 *
 * @author axdxa
 */
public class MqException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public MqException(String msg) {
        super(msg);
    }
}
