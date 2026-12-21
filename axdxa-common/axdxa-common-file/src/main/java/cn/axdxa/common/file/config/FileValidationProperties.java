package cn.axdxa.common.file.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 上传文件内容校验配置，可随业务收窄，不能用配置绕过危险内容检查。
 *
 * @author axdxa
 */
@Data
@ConfigurationProperties(prefix = "axdxa.file-validation")
public class FileValidationProperties {

    /**
     * 是否启用上传内容校验，默认开启。
     */
    private boolean enabled = true;

    /**
     * 扩展名白名单（不含点），未配置时允许各上传入口原已允许的类型。
     */
    private List<String> allowedExtensions = new ArrayList<>();

    /**
     * 返回规范化后的扩展名白名单。
     *
     * @return 小写扩展名列表
     */
    public List<String> normalizedAllowedExtensions() {
        if (allowedExtensions == null) {
            return List.of();
        }
        return allowedExtensions.stream()
            .filter(extension -> extension != null && !extension.isBlank())
            .map(extension -> extension.strip().toLowerCase(Locale.ROOT))
            .map(extension -> extension.startsWith(".") ? extension.substring(1) : extension)
            .distinct()
            .toList();
    }
}
