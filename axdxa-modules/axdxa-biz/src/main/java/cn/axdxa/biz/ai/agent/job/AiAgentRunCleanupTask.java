package cn.axdxa.biz.ai.agent.job;

import cn.axdxa.biz.ai.agent.service.IAiAgentRunService;
import cn.axdxa.biz.ai.agent.session.AiAgentMemoryService;
import cn.axdxa.biz.ai.agent.service.AiAgentTaskService;
import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.session.SessionService;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * AI 智能体运行记录清理任务（清理超过保留期的 biz_ai_agent_run 记录）
 *
 * <p>任务与 AI 业务同属 axdxa-biz，放在 ai.agent.job 包下随业务一起部署，不再绕到 axdxa-job 模块；
 * SnailJob 的执行器扫描沿用 Spring 的 cn.axdxa 包路径。在 SnailJob 后台创建定时任务，执行器名称
 * {@code aiAgentRunCleanupTask}；默认保留天数由 {@code axdxa.ai.run-retention-days} 配置（默认 30 天）。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
@Component
@RequiredArgsConstructor
@JobExecutor(name = "aiAgentRunCleanupTask")
public class AiAgentRunCleanupTask {

    /** 智能体运行记录 Service（清理超过保留期的记录） */
    private final IAiAgentRunService aiAgentRunService;

    /** Spring AI 会话服务（清理到期会话及其事件） */
    private final SessionService sessionService;

    /** 长期记忆服务（清理到期记忆） */
    private final AiAgentMemoryService memoryService;

    /** 外部异步任务服务（清理结果已过期的任务） */
    private final AiAgentTaskService taskService;

    /**
     * 执行运行记录清理
     *
     * @param jobArgs 任务参数
     * @return 执行结果（包含删除条数）
     */
    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int deleted = aiAgentRunService.cleanExpiredRuns();
        int deletedSessions = sessionService.deleteExpiredSessions(Instant.now());
        int deletedMemories = memoryService.deleteExpired();
        int deletedTasks = taskService.cleanupExpired();
        return ExecuteResult.success("deletedRuns=" + deleted + ", deletedSessions=" + deletedSessions
            + ", deletedMemories=" + deletedMemories + ", deletedTasks=" + deletedTasks);
    }
}
