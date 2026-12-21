package cn.axdxa.common.file.config;

import cn.axdxa.common.file.validator.FileContentValidator;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * 文件内容校验自动装配，供上传模块直接注入。
 *
 * @author axdxa
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "axdxa.file-validation", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(FileValidationProperties.class)
public class FileValidationAutoConfiguration {

    /**
     * 注册可复用的校验服务。
     *
     * @param properties 文件校验配置
     * @return 可复用的内容校验服务
     */
    @Bean
    @ConditionalOnMissingBean
    public FileContentValidator fileContentValidator(FileValidationProperties properties) {
        return new FileContentValidator(properties);
    }
}
