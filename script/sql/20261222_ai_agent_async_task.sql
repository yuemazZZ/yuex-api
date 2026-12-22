-- ----------------------------
-- AI 智能体外部异步调用任务表（MySQL 版）
-- 2026-12-22
--
-- 用途：/open/ai/agent/{agentCode}/runs 提交异步任务、轮询状态与结果；与运行记录 biz_ai_agent_run 分离，
--       保留同步 /invoke 与 SSE /invoke/stream 不变。
-- 说明：增量脚本，不修改 V5 全量基线；在 20261222_ai_agent_memory.sql 之后执行。
-- 执行：mysql -u root -p axdxa-vue < script/sql/20261222_ai_agent_async_task.sql
-- ----------------------------

CREATE TABLE `biz_ai_agent_task` (
  `task_id` bigint NOT NULL COMMENT '异步任务ID（对外即 runId）',
  `agent_id` bigint NOT NULL COMMENT '智能体ID',
  `agent_code` varchar(64) NOT NULL COMMENT '智能体编码',
  `caller_id` bigint NOT NULL COMMENT '外部调用方ID',
  `caller_name` varchar(100) NOT NULL DEFAULT '' COMMENT '调用方名称（冗余）',
  `request_id` varchar(64) NOT NULL COMMENT '调用方 X-Request-Id（幂等键）',
  `request_json` longtext COMMENT '提交时的请求体（variables / requestedModelCode / bizKey / sessionKey / endUser / userType；执行完成或失败后清空）',
  `status` varchar(16) NOT NULL COMMENT '任务状态（QUEUED/RUNNING/SUCCESS/FAILED/CANCELLED）',
  `run_id` bigint DEFAULT NULL COMMENT '执行后的运行记录ID（biz_ai_agent_run.run_id）',
  `result_json` longtext COMMENT '成功结果快照（AiAgentInvokeResult JSON；仅保留到 result_expires_at）',
  `error_code` varchar(64) DEFAULT NULL COMMENT '失败错误码',
  `error_msg` varchar(500) DEFAULT NULL COMMENT '失败信息',
  `queued_at` datetime NOT NULL COMMENT '进入队列时间',
  `started_at` datetime DEFAULT NULL COMMENT '开始执行时间',
  `finished_at` datetime DEFAULT NULL COMMENT '结束时间',
  `result_expires_at` datetime DEFAULT NULL COMMENT '结果保留到期时间（到期后清理任务行）',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`task_id`) USING BTREE,
  UNIQUE KEY `uk_biz_ai_agent_task_caller_request` (`caller_id`, `request_id`) USING BTREE,
  KEY `idx_biz_ai_agent_task_status_queued` (`status`, `queued_at`) USING BTREE,
  KEY `idx_biz_ai_agent_task_result_expires` (`result_expires_at`) USING BTREE,
  KEY `idx_biz_ai_agent_task_agent_time` (`agent_code`, `create_time`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 智能体外部异步调用任务表';
