-- ----------------------------
-- AI 智能体长期记忆（MySQL 版）
-- 2026-12-22
--
-- 内容：新增 biz_ai_agent_memory 表；scope 为 agentCode + callerType + callerIdentity + userType + userId
--       （长期记忆跨会话，不含 sessionKey）。向量索引等 Embedding / 向量库就绪后再加。
-- 说明：本脚本为增量脚本，不修改 V5 全量基线；在 20261222_ai_agent_session.sql 之后执行。
-- 执行：mysql -u root -p axdxa-vue < script/sql/20261222_ai_agent_memory.sql
-- ----------------------------

CREATE TABLE `biz_ai_agent_memory` (
  `memory_id` bigint NOT NULL COMMENT '记忆ID',
  `agent_id` bigint NOT NULL COMMENT '智能体ID',
  `agent_code` varchar(64) NOT NULL COMMENT '智能体编码（冗余）',
  `scope_hash` char(64) NOT NULL COMMENT '长期记忆 scope 的 sha256（agentCode:callerType:callerIdentity:userType:userId）',
  `caller_type` varchar(16) NOT NULL COMMENT '调用来源（SERVICE/HTTP/ADMIN_DEBUG）',
  `caller_identity` varchar(128) NOT NULL COMMENT '调用方维度（HTTP=callerId；SERVICE=callerName；ADMIN_DEBUG=admin）',
  `user_type` varchar(32) NOT NULL COMMENT '最终用户类型',
  `user_id` varchar(128) NOT NULL COMMENT '最终用户标识',
  `memory_type` varchar(20) NOT NULL COMMENT '记忆类型（user/feedback/project/reference）',
  `memory_key` varchar(100) NOT NULL COMMENT '记忆 key（同一 scope 内唯一，类似文件名）',
  `name` varchar(150) NOT NULL COMMENT '记忆标题（索引展示）',
  `description` varchar(300) NOT NULL COMMENT '一句话描述（索引展示，用于判断是否需要查看）',
  `content` longtext NOT NULL COMMENT '记忆正文（Markdown）',
  `source_run_id` bigint DEFAULT NULL COMMENT '写入该记忆的运行记录ID（审计用）',
  `ttl_at` datetime DEFAULT NULL COMMENT '过期时间（NULL 表示不过期）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`memory_id`) USING BTREE,
  UNIQUE KEY `uk_biz_ai_agent_memory_scope_key` (`scope_hash`, `memory_key`) USING BTREE,
  KEY `idx_biz_ai_agent_memory_scope_updated` (`scope_hash`, `update_time`) USING BTREE,
  KEY `idx_biz_ai_agent_memory_ttl` (`ttl_at`) USING BTREE,
  KEY `idx_biz_ai_agent_memory_agent` (`agent_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 智能体长期记忆表';
