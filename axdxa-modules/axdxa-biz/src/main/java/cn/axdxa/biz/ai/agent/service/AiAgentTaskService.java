package cn.axdxa.biz.ai.agent.service;

import cn.axdxa.biz.ai.agent.domain.AiAgent;
import cn.axdxa.biz.ai.agent.domain.AiAgentTask;
import cn.axdxa.biz.ai.agent.domain.dto.AgentCallerContext;
import cn.axdxa.biz.ai.agent.domain.dto.AiAgentOpenRequest;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentTaskView;
import cn.axdxa.biz.ai.agent.enums.AiAgentTaskStatus;
import cn.axdxa.biz.ai.agent.mapper.AiAgentMapper;
import cn.axdxa.biz.ai.agent.mapper.AiAgentTaskMapper;
import cn.axdxa.biz.ai.config.AiProperties;
import cn.axdxa.biz.ai.enums.AiStatus;
import cn.axdxa.common.core.service.ai.AiAgentErrorCode;
import cn.axdxa.common.core.service.ai.AiAgentInvokeException;
import cn.axdxa.common.core.service.ai.AiAgentInvokeResult;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.json.utils.JsonUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

/**
 * 智能体外部异步调用任务服务
 *
 * <p>提交只入队（QUEUED）并立即返回；由 AiAgentTaskWorker 轮询领取执行，执行结果短期落库供轮询。
 * 与同步 /invoke 的 Redis 幂等不同，异步任务使用表唯一键 (caller_id, request_id) 做持久幂等。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiAgentTaskService {

    /** 任务 Mapper */
    private final AiAgentTaskMapper taskMapper;

    /** 智能体 Mapper（提交时做存在 / 发布 / 启用预校验） */
    private final AiAgentMapper agentMapper;

    /** AI 模块配置 */
    private final AiProperties aiProperties;

    /**
     * 提交异步任务（幂等；队列满快速拒绝，不阻塞等待）
     *
     * @param caller    已认证调用方
     * @param agentCode 智能体编码
     * @param body      请求体
     * @param requestId 调用方 X-Request-Id（幂等键）
     * @return 任务实体
     */
    public AiAgentTask submit(AgentCallerContext caller, String agentCode, AiAgentOpenRequest body, String requestId) {
        // 1. 持久幂等：同调用方 + requestId 已存在且未过期，直接返回原任务
        AiAgentTask existing = taskMapper.selectOne(Wrappers.<AiAgentTask>lambdaQuery()
            .eq(AiAgentTask::getCallerId, caller.getCallerId())
            .eq(AiAgentTask::getRequestId, requestId));
        Date now = new Date();
        if (existing != null) {
            if (existing.getResultExpiresAt() != null && existing.getResultExpiresAt().before(now)) {
                taskMapper.deleteById(existing.getTaskId());
            } else {
                return existing;
            }
        }
        // 2. 智能体预校验（未发布 / 停用直接同步拒绝，不进入队列）
        AiAgent agent = agentMapper.selectOne(Wrappers.<AiAgent>lambdaQuery().eq(AiAgent::getAgentCode, agentCode));
        if (agent == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_NOT_FOUND, "智能体不存在：" + agentCode);
        }
        if (agent.getPublishedVersionId() == null) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_NOT_PUBLISHED, "智能体尚未发布：" + agentCode);
        }
        if (!AiStatus.ENABLED.getCode().equals(agent.getStatus())) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_DISABLED, "智能体已停用：" + agentCode);
        }
        // 3. 有界队列：QUEUED + RUNNING 达到上限快速拒绝，避免无限堆积
        long active = countActive();
        if (active >= Math.max(1, aiProperties.getAsyncQueueLimit())) {
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_BUSY, "异步任务队列已满，请稍后重试");
        }
        // 4. 落库排队任务
        AiAgentTask task = new AiAgentTask();
        task.setAgentId(agent.getAgentId());
        task.setAgentCode(agent.getAgentCode());
        task.setCallerId(caller.getCallerId());
        task.setCallerName(StringUtils.isBlank(caller.getCallerName()) ? "" : caller.getCallerName());
        task.setRequestId(requestId);
        task.setRequestJson(JsonUtils.toJsonString(body == null ? new AiAgentOpenRequest() : body));
        task.setStatus(AiAgentTaskStatus.QUEUED.getCode());
        task.setQueuedAt(now);
        task.setCreateTime(now);
        try {
            taskMapper.insert(task);
            return task;
        } catch (DuplicateKeyException e) {
            // 并发提交同一 requestId：返回先落库的那条
            AiAgentTask winner = taskMapper.selectOne(Wrappers.<AiAgentTask>lambdaQuery()
                .eq(AiAgentTask::getCallerId, caller.getCallerId())
                .eq(AiAgentTask::getRequestId, requestId));
            if (winner != null) {
                return winner;
            }
            throw new AiAgentInvokeException(AiAgentErrorCode.AGENT_DUPLICATE_REQUEST, "同一 requestId 正在提交中，请稍后重试");
        }
    }

    /**
     * 查询任务状态（只能查询本调用方自己的任务）
     *
     * @param taskId   任务ID
     * @param callerId 调用方ID
     * @return 任务视图
     */
    public AiAgentTaskView view(Long taskId, Long callerId) {
        return toView(requireOwned(taskId, callerId));
    }

    /**
     * 取消排队中的任务（RUNNING / 已完成不可取消）
     *
     * @param taskId   任务ID
     * @param callerId 调用方ID
     * @return 取消后的任务视图
     */
    public AiAgentTaskView cancel(Long taskId, Long callerId) {
        AiAgentTask task = requireOwned(taskId, callerId);
        if (AiAgentTaskStatus.CANCELLED.getCode().equals(task.getStatus())) {
            return toView(task);
        }
        if (!AiAgentTaskStatus.QUEUED.getCode().equals(task.getStatus())) {
            throw new AiAgentInvokeException(AiAgentErrorCode.TASK_NOT_CANCELLABLE, "任务已开始执行或已结束，不能取消");
        }
        Date now = new Date();
        int rows = taskMapper.update(null, Wrappers.<AiAgentTask>lambdaUpdate()
            .eq(AiAgentTask::getTaskId, taskId)
            .eq(AiAgentTask::getStatus, AiAgentTaskStatus.QUEUED.getCode())
            .set(AiAgentTask::getStatus, AiAgentTaskStatus.CANCELLED.getCode())
            .set(AiAgentTask::getFinishedAt, now)
            .set(AiAgentTask::getResultExpiresAt, plusHours(now, resultTtlHours()))
            .set(AiAgentTask::getUpdateTime, now)
            .set(AiAgentTask::getRequestJson, null));
        if (rows == 0) {
            AiAgentTask latest = requireOwned(taskId, callerId);
            if (AiAgentTaskStatus.CANCELLED.getCode().equals(latest.getStatus())) {
                return toView(latest);
            }
            throw new AiAgentInvokeException(AiAgentErrorCode.TASK_NOT_CANCELLABLE, "任务已开始执行或已结束，不能取消");
        }
        return toView(requireOwned(taskId, callerId));
    }

    /**
     * 领取下一个排队任务（CAS：QUEUED → RUNNING，多实例安全）
     *
     * @return 已领取的任务；没有可执行任务返回 null
     */
    public AiAgentTask claimNext() {
        List<AiAgentTask> candidates = taskMapper.selectList(Wrappers.<AiAgentTask>lambdaQuery()
            .eq(AiAgentTask::getStatus, AiAgentTaskStatus.QUEUED.getCode())
            .orderByAsc(AiAgentTask::getQueuedAt)
            .orderByAsc(AiAgentTask::getTaskId)
            .last("limit 3"));
        Date now = new Date();
        for (AiAgentTask candidate : candidates) {
            int rows = taskMapper.update(null, Wrappers.<AiAgentTask>lambdaUpdate()
                .eq(AiAgentTask::getTaskId, candidate.getTaskId())
                .eq(AiAgentTask::getStatus, AiAgentTaskStatus.QUEUED.getCode())
                .set(AiAgentTask::getStatus, AiAgentTaskStatus.RUNNING.getCode())
                .set(AiAgentTask::getStartedAt, now)
                .set(AiAgentTask::getUpdateTime, now));
            if (rows == 1) {
                candidate.setStatus(AiAgentTaskStatus.RUNNING.getCode());
                candidate.setStartedAt(now);
                candidate.setUpdateTime(now);
                return candidate;
            }
        }
        return null;
    }

    /**
     * 标记任务成功（写入结果快照，清理请求体）
     *
     * @param taskId 任务ID
     * @param result 调用结果
     */
    public void markSuccess(Long taskId, AiAgentInvokeResult result) {
        Date now = new Date();
        AiAgentInvokeResult snapshot = result == null ? new AiAgentInvokeResult() : result;
        taskMapper.update(null, Wrappers.<AiAgentTask>lambdaUpdate()
            .eq(AiAgentTask::getTaskId, taskId)
            .set(AiAgentTask::getStatus, AiAgentTaskStatus.SUCCESS.getCode())
            .set(AiAgentTask::getRunId, parseRunId(snapshot.getRunId()))
            .set(AiAgentTask::getResultJson, JsonUtils.toJsonString(snapshot))
            .set(AiAgentTask::getErrorCode, null)
            .set(AiAgentTask::getErrorMsg, null)
            .set(AiAgentTask::getFinishedAt, now)
            .set(AiAgentTask::getResultExpiresAt, plusHours(now, resultTtlHours()))
            .set(AiAgentTask::getUpdateTime, now)
            .set(AiAgentTask::getRequestJson, null));
    }

    /**
     * 标记任务失败（错误码 / 信息保留到结果过期）
     *
     * @param taskId    任务ID
     * @param errorCode 错误码
     * @param message   错误信息
     * @param runId     执行生成的运行记录ID（可空）
     */
    public void markFailed(Long taskId, AiAgentErrorCode errorCode, String message, String runId) {
        Date now = new Date();
        taskMapper.update(null, Wrappers.<AiAgentTask>lambdaUpdate()
            .eq(AiAgentTask::getTaskId, taskId)
            .set(AiAgentTask::getStatus, AiAgentTaskStatus.FAILED.getCode())
            .set(AiAgentTask::getRunId, parseRunId(runId))
            .set(AiAgentTask::getErrorCode, (errorCode == null ? AiAgentErrorCode.AGENT_INTERNAL_ERROR : errorCode).name())
            .set(AiAgentTask::getErrorMsg, truncate(message, 500))
            .set(AiAgentTask::getFinishedAt, now)
            .set(AiAgentTask::getResultExpiresAt, plusHours(now, resultTtlHours()))
            .set(AiAgentTask::getUpdateTime, now)
            .set(AiAgentTask::getRequestJson, null));
    }

    /**
     * 清理结果已过期的任务（同时清理失败信息 / 已取消记录）
     *
     * @return 删除条数
     */
    public int cleanupExpired() {
        return taskMapper.delete(Wrappers.<AiAgentTask>lambdaQuery()
            .isNotNull(AiAgentTask::getResultExpiresAt)
            .lt(AiAgentTask::getResultExpiresAt, new Date()));
    }

    /**
     * 回收超时的 RUNNING 任务（工作实例异常退出兜底；不会重试，直接标记 FAILED）
     *
     * @param staleMinutes 超过多少分钟视为失联
     * @return 回收条数
     */
    public int recoverStaleRunning(int staleMinutes) {
        Date cutoff = new Date(System.currentTimeMillis() - Math.max(1, staleMinutes) * 60_000L);
        Date now = new Date();
        return taskMapper.update(null, Wrappers.<AiAgentTask>lambdaUpdate()
            .eq(AiAgentTask::getStatus, AiAgentTaskStatus.RUNNING.getCode())
            .lt(AiAgentTask::getStartedAt, cutoff)
            .set(AiAgentTask::getStatus, AiAgentTaskStatus.FAILED.getCode())
            .set(AiAgentTask::getErrorCode, AiAgentErrorCode.AGENT_INTERNAL_ERROR.name())
            .set(AiAgentTask::getErrorMsg, "任务执行超时或工作实例异常终止")
            .set(AiAgentTask::getFinishedAt, now)
            .set(AiAgentTask::getResultExpiresAt, plusHours(now, resultTtlHours()))
            .set(AiAgentTask::getUpdateTime, now)
            .set(AiAgentTask::getRequestJson, null));
    }

    /**
     * 当前未完成任务数（QUEUED + RUNNING）
     *
     * @return 数量
     */
    public long countActive() {
        Long count = taskMapper.selectCount(Wrappers.<AiAgentTask>lambdaQuery()
            .in(AiAgentTask::getStatus, AiAgentTaskStatus.QUEUED.getCode(), AiAgentTaskStatus.RUNNING.getCode()));
        return count == null ? 0L : count;
    }

    /**
     * 读取调用方自己的任务
     *
     * @param taskId   任务ID
     * @param callerId 调用方ID
     * @return 任务实体
     */
    private AiAgentTask requireOwned(Long taskId, Long callerId) {
        AiAgentTask task = taskId == null ? null : taskMapper.selectById(taskId);
        if (task == null || !task.getCallerId().equals(callerId)
            || (task.getResultExpiresAt() != null && task.getResultExpiresAt().before(new Date()))) {
            throw new AiAgentInvokeException(AiAgentErrorCode.TASK_NOT_FOUND, "任务不存在或已过期");
        }
        return task;
    }

    /**
     * 实体转公开视图（解析结果快照）
     *
     * @param task 任务实体
     * @return 任务视图
     */
    private AiAgentTaskView toView(AiAgentTask task) {
        AiAgentInvokeResult result = null;
        if (AiAgentTaskStatus.SUCCESS.getCode().equals(task.getStatus()) && StringUtils.isNotBlank(task.getResultJson())) {
            try {
                result = JsonUtils.parseObject(task.getResultJson(), AiAgentInvokeResult.class);
            } catch (Exception e) {
                log.warn("解析异步智能体任务结果失败，taskId={}", task.getTaskId());
            }
        }
        return AiAgentTaskView.builder()
            .runId(String.valueOf(task.getTaskId()))
            .status(task.getStatus())
            .agentCode(task.getAgentCode())
            .requestId(task.getRequestId())
            .invokeRunId(task.getRunId() == null ? null : String.valueOf(task.getRunId()))
            .errorCode(task.getErrorCode())
            .errorMsg(task.getErrorMsg())
            .queuedAt(task.getQueuedAt())
            .startedAt(task.getStartedAt())
            .finishedAt(task.getFinishedAt())
            .resultExpiresAt(task.getResultExpiresAt())
            .result(result)
            .build();
    }

    /**
     * 解析运行记录ID（非数字返回 null）
     *
     * @param runId 运行ID字符串
     * @return Long 或 null
     */
    private Long parseRunId(String runId) {
        if (StringUtils.isBlank(runId)) {
            return null;
        }
        try {
            return Long.valueOf(runId);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 结果保留小时数（至少 1）
     *
     * @return 小时
     */
    private int resultTtlHours() {
        return Math.max(1, aiProperties.getAsyncResultTtlHours());
    }

    /**
     * 日期加小时
     *
     * @param base  基准
     * @param hours 小时
     * @return 新日期
     */
    private Date plusHours(Date base, int hours) {
        return new Date(base.getTime() + hours * 3600_000L);
    }

    /**
     * 截断字符串
     *
     * @param text 原文本
     * @param max  最大长度
     * @return 截断文本
     */
    private String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }
}
