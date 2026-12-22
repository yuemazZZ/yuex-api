-- ----------------------------
-- AI 智能体外部异步调用任务表（PostgreSQL 版，对应 MySQL：script/sql/20261222_ai_agent_async_task.sql）
-- 2026-12-22
-- ----------------------------

CREATE TABLE biz_ai_agent_task (
    task_id            bigint         NOT NULL,
    agent_id           bigint         NOT NULL,
    agent_code         varchar(64)    NOT NULL,
    caller_id          bigint         NOT NULL,
    caller_name        varchar(100)   NOT NULL DEFAULT '',
    request_id         varchar(64)    NOT NULL,
    request_json       text,
    status             varchar(16)    NOT NULL,
    run_id             bigint,
    result_json        text,
    error_code         varchar(64),
    error_msg          varchar(500),
    queued_at          timestamp      NOT NULL,
    started_at         timestamp,
    finished_at        timestamp,
    result_expires_at  timestamp,
    create_time        timestamp      NOT NULL,
    update_time        timestamp,
    CONSTRAINT pk_biz_ai_agent_task PRIMARY KEY (task_id)
);

COMMENT ON TABLE biz_ai_agent_task IS 'AI 智能体外部异步调用任务表';
COMMENT ON COLUMN biz_ai_agent_task.task_id IS '异步任务ID（对外即 runId）';
COMMENT ON COLUMN biz_ai_agent_task.agent_id IS '智能体ID';
COMMENT ON COLUMN biz_ai_agent_task.agent_code IS '智能体编码';
COMMENT ON COLUMN biz_ai_agent_task.caller_id IS '外部调用方ID';
COMMENT ON COLUMN biz_ai_agent_task.caller_name IS '调用方名称（冗余）';
COMMENT ON COLUMN biz_ai_agent_task.request_id IS '调用方 X-Request-Id（幂等键）';
COMMENT ON COLUMN biz_ai_agent_task.request_json IS '提交时的请求体（variables / requestedModelCode / bizKey / sessionKey / endUser / userType；执行完成或失败后清空）';
COMMENT ON COLUMN biz_ai_agent_task.status IS '任务状态（QUEUED/RUNNING/SUCCESS/FAILED/CANCELLED）';
COMMENT ON COLUMN biz_ai_agent_task.run_id IS '执行后的运行记录ID（biz_ai_agent_run.run_id）';
COMMENT ON COLUMN biz_ai_agent_task.result_json IS '成功结果快照（AiAgentInvokeResult JSON；仅保留到 result_expires_at）';
COMMENT ON COLUMN biz_ai_agent_task.error_code IS '失败错误码';
COMMENT ON COLUMN biz_ai_agent_task.error_msg IS '失败信息';
COMMENT ON COLUMN biz_ai_agent_task.queued_at IS '进入队列时间';
COMMENT ON COLUMN biz_ai_agent_task.started_at IS '开始执行时间';
COMMENT ON COLUMN biz_ai_agent_task.finished_at IS '结束时间';
COMMENT ON COLUMN biz_ai_agent_task.result_expires_at IS '结果保留到期时间（到期后清理任务行）';
COMMENT ON COLUMN biz_ai_agent_task.create_time IS '创建时间';
COMMENT ON COLUMN biz_ai_agent_task.update_time IS '更新时间';

CREATE UNIQUE INDEX uk_biz_ai_agent_task_caller_request ON biz_ai_agent_task (caller_id, request_id);
CREATE INDEX idx_biz_ai_agent_task_status_queued ON biz_ai_agent_task (status, queued_at);
CREATE INDEX idx_biz_ai_agent_task_result_expires ON biz_ai_agent_task (result_expires_at);
CREATE INDEX idx_biz_ai_agent_task_agent_time ON biz_ai_agent_task (agent_code, create_time);
