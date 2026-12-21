package cn.axdxa.common.mineru.config;

import cn.axdxa.common.mineru.client.MineruApiClient;
import cn.axdxa.common.mineru.service.MineruParseService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * MinerU 云端解析自动装配。
 *
 * <p>引入 {@code axdxa-common-mineru} 即装配客户端与解析服务；未配置 Token 也能启动，
 * 首次实际调用时才快速失败，避免非文档业务因缺少 MinerU 配置无法启动。</p>
 *
 * @author axdxa
 */
@AutoConfiguration
@EnableConfigurationProperties(MineruProperties.class)
public class MineruAutoConfiguration {

    /**
     * MinerU API 客户端 Bean。
     *
     * @param properties 解析配置
     * @return 客户端实例
     */
    @Bean
    @ConditionalOnMissingBean
    public MineruApiClient mineruApiClient(MineruProperties properties) {
        return new MineruApiClient(properties);
    }

    /**
     * MinerU 解析服务 Bean。
     *
     * @param client     客户端
     * @param properties 解析配置
     * @return 解析服务实例
     */
    @Bean
    @ConditionalOnMissingBean
    public MineruParseService mineruParseService(MineruApiClient client, MineruProperties properties) {
        return new MineruParseService(client, properties);
    }
}
