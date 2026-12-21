package cn.axdxa.common.file.validator;

import cn.axdxa.common.core.exception.base.BaseException;

import java.io.Serial;

/**
 * 文件内容不符合上传规则时抛出的异常，由项目统一异常处理器返回业务错误。
 *
 * @author axdxa
 */
public class FileValidationException extends BaseException {

    /** 文件校验异常序列化标识。 */
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 使用消息键创建校验失败异常。
     *
     * @param code 国际化消息键，如 {@code file.validation.type}
     * @param args 消息格式化参数
     */
    public FileValidationException(String code, Object[] args) {
        super("file", code, args, null);
    }

    /**
     * 获取校验失败的消息键。
     *
     * @return 国际化消息键
     */
    public String getMessageKey() {
        return getCode();
    }
}
