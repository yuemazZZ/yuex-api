package cn.axdxa.common.file.validator;

/**
 * 文件内容校验结果，供上传和业务入口共享可信的类型与扩展名。
 *
 * @param extension 规范化后无点的扩展名
 * @param contentType 根据内容确定的标准 MIME 类型
 * @param size 文件字节数
 * @author axdxa
 */
public record FileValidationResult(String extension, String contentType, long size) {

    /**
     * 生成存储使用的文件后缀。
     *
     * @return 以点开头的小写扩展名
     */
    public String suffix() {
        return "." + extension;
    }
}
