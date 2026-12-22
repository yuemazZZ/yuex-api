package cn.axdxa.biz.ai.config;

import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.jdbc.JdbcSessionRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.time.Duration;
import java.util.Set;

/**
 * 智能体会话记忆装配（Spring AI 2.1 Session API + JDBC 仓库）
 *
 * <p>Sprint AI 2.1 的 spring-ai-session-jdbc 不提供自动配置，这里显式装配
 * JdbcSessionRepository 与 DefaultSessionService；表由增量 SQL 脚本创建
 * （AI_SESSION / AI_SESSION_INDEX / AI_SESSION_EVENT），不使用内存仓库。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Configuration
public class AiSessionConfig {

    /**
     * 会话 JDBC 仓库（复用主数据源的动态路由 DataSource；方言自动探测）
     *
     * @param dataSource 主数据源
     * @return JDBC 会话仓库
     */
    @Bean
    public JdbcSessionRepository jdbcSessionRepository(DataSource dataSource) {
        return JdbcSessionRepository.builder()
            .dataSource(dataSource)
            .indexedAttributes(Set.of("agentName", "callerType", "callerIdentity", "userType", "userId", "sessionKey"))
            .build();
    }

    /**
     * 会话服务（默认 TTL 30 天；不允许追加系统消息，系统提示词由运行时每轮传入）
     *
     * @param sessionRepository 会话仓库
     * @return 会话服务
     */
    @Bean
    public SessionService sessionService(SessionRepository sessionRepository) {
        return DefaultSessionService.builder()
            .sessionRepository(sessionRepository)
            .defaultTimeToLive(Duration.ofDays(30))
            .allowSystemMessages(false)
            .build();
    }
}
