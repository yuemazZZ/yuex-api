-- ----------------------------
-- AI 智能体定义、版本、运行记录、外部调用方（MySQL 版）
-- 2026-12-22
--
-- 内容：
--   1) 新增 5 张表：biz_ai_agent / biz_ai_agent_version / biz_ai_agent_run /
--      biz_ai_agent_caller / biz_ai_agent_caller_agent；
--   2) 新增「AI 管理」下的智能体、调用方、运行记录菜单及按钮权限，并授予管理员角色；
--   3) 不新增字典（状态复用 biz_ai_status，输出格式等由后端枚举维护）。
-- 说明：本脚本为增量脚本，不修改 V5 全量基线；在 20261222_ai_model_definition.sql 等既有 AI 增量之后执行。
-- 执行：mysql -u root -p axdxa-vue < script/sql/20261222_ai_agent.sql
-- ----------------------------

-- ----------------------------
-- 1、AI 智能体定义表
-- ----------------------------
CREATE TABLE `biz_ai_agent` (
  `agent_id` bigint NOT NULL COMMENT '智能体ID',
  `agent_code` varchar(64) NOT NULL COMMENT '智能体编码（后端服务调用标识，创建后不可改，软删后不复用）',
  `agent_name` varchar(100) NOT NULL COMMENT '智能体名称',
  `description` varchar(500) DEFAULT NULL COMMENT '智能体说明',
  `icon` varchar(255) DEFAULT NULL COMMENT '图标',
  `status` char(1) NOT NULL DEFAULT '1' COMMENT '状态（0启用 1停用；首次发布成功后置0）',
  `draft_version_id` bigint DEFAULT NULL COMMENT '当前草稿版本ID（逻辑关联 biz_ai_agent_version.version_id）',
  `published_version_id` bigint DEFAULT NULL COMMENT '当前已发布版本ID（NULL 表示从未发布）',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序（升序）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
  PRIMARY KEY (`agent_id`) USING BTREE,
  UNIQUE KEY `uk_biz_ai_agent_code` (`agent_code`) USING BTREE,
  KEY `idx_biz_ai_agent_status_sort` (`status`, `sort_order`) USING BTREE,
  KEY `idx_biz_ai_agent_published_version` (`published_version_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 智能体定义表';

-- ----------------------------
-- 2、AI 智能体版本快照表
-- ----------------------------
CREATE TABLE `biz_ai_agent_version` (
  `version_id` bigint NOT NULL COMMENT '版本ID',
  `agent_id` bigint NOT NULL COMMENT '智能体ID（逻辑关联 biz_ai_agent.agent_id）',
  `version_no` int NOT NULL COMMENT '版本号（同一智能体从1递增）',
  `source_version_id` bigint DEFAULT NULL COMMENT '来源版本ID（回滚/克隆时记录）',
  `config_json` longtext NOT NULL COMMENT '配置快照（受控 DTO 序列化；禁止放密钥）',
  `change_log` varchar(500) DEFAULT NULL COMMENT '变更说明',
  `publish_time` datetime DEFAULT NULL COMMENT '发布时间（NULL 表示草稿；非空后快照不可再改）',
  `publish_by` bigint DEFAULT NULL COMMENT '发布人',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`version_id`) USING BTREE,
  UNIQUE KEY `uk_biz_ai_agent_version_no` (`agent_id`, `version_no`) USING BTREE,
  KEY `idx_biz_ai_agent_version_agent` (`agent_id`, `version_no`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 智能体版本快照表';

-- ----------------------------
-- 3、AI 智能体运行记录表
-- ----------------------------
CREATE TABLE `biz_ai_agent_run` (
  `run_id` bigint NOT NULL COMMENT '运行ID（接口返回时转字符串）',
  `trace_id` varchar(64) DEFAULT NULL COMMENT '链路追踪ID',
  `agent_id` bigint NOT NULL COMMENT '智能体ID',
  `agent_code` varchar(64) NOT NULL COMMENT '智能体编码（冗余）',
  `version_id` bigint NOT NULL COMMENT '实际使用的版本ID',
  `version_no` int NOT NULL COMMENT '实际使用的版本号',
  `caller_type` varchar(16) NOT NULL COMMENT '调用来源（SERVICE/HTTP/ADMIN_DEBUG）',
  `caller_id` bigint DEFAULT NULL COMMENT '外部调用方ID（仅 HTTP）',
  `caller_name` varchar(100) DEFAULT NULL COMMENT '调用方标识',
  `request_id` varchar(64) DEFAULT NULL COMMENT '调用方请求ID（外部 HTTP 必填，用于幂等）',
  `biz_key` varchar(100) DEFAULT NULL COMMENT '调用方业务标识',
  `model_code` varchar(64) DEFAULT NULL COMMENT '实际使用模型编码',
  `model_name` varchar(100) DEFAULT NULL COMMENT '实际使用模型名称',
  `provider_id` bigint DEFAULT NULL COMMENT '供应商ID',
  `upstream_model` varchar(255) DEFAULT NULL COMMENT '上游模型名快照',
  `request_params_json` text COMMENT '本次实际参数与开关快照',
  `input_text` text COMMENT '输入快照（仅 ADMIN_DEBUG 保存，截断）',
  `output_text` text COMMENT '输出快照（仅 ADMIN_DEBUG 保存，截断）',
  `status` varchar(16) NOT NULL COMMENT '运行状态（RUNNING/SUCCESS/FAILED）',
  `error_code` varchar(64) DEFAULT NULL COMMENT '错误码',
  `error_msg` varchar(500) DEFAULT NULL COMMENT '错误信息（脱敏、截断）',
  `finish_reason` varchar(32) DEFAULT NULL COMMENT '模型结束原因',
  `prompt_tokens` int DEFAULT NULL COMMENT '输入 token 数',
  `completion_tokens` int DEFAULT NULL COMMENT '输出 token 数',
  `total_tokens` int DEFAULT NULL COMMENT '合计 token 数',
  `duration_ms` int DEFAULT NULL COMMENT '端到端耗时（毫秒）',
  `start_time` datetime NOT NULL COMMENT '开始时间',
  `finish_time` datetime DEFAULT NULL COMMENT '结束时间',
  `create_by` bigint DEFAULT NULL COMMENT '创建者（管理员调试时记用户ID）',
  `create_time` datetime NOT NULL COMMENT '记录时间',
  PRIMARY KEY (`run_id`) USING BTREE,
  KEY `idx_biz_ai_agent_run_agent_time` (`agent_id`, `create_time`) USING BTREE,
  KEY `idx_biz_ai_agent_run_code_time` (`agent_code`, `create_time`) USING BTREE,
  KEY `idx_biz_ai_agent_run_caller_time` (`caller_id`, `create_time`) USING BTREE,
  KEY `idx_biz_ai_agent_run_biz_key` (`biz_key`) USING BTREE,
  KEY `idx_biz_ai_agent_run_trace` (`trace_id`) USING BTREE,
  KEY `idx_biz_ai_agent_run_request` (`request_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 智能体运行记录表';

-- ----------------------------
-- 4、AI 智能体外部调用方表
-- ----------------------------
CREATE TABLE `biz_ai_agent_caller` (
  `caller_id` bigint NOT NULL COMMENT '调用方ID',
  `caller_code` varchar(64) NOT NULL COMMENT '调用方编码（唯一）',
  `caller_name` varchar(100) NOT NULL COMMENT '调用方名称',
  `app_key` varchar(64) NOT NULL COMMENT 'AppKey（请求标识，全局唯一）',
  `secret_ciphertext` text NOT NULL COMMENT '签名密钥密文（AES-256-GCM，AAD 绑定 callerId）',
  `secret_hint` varchar(16) NOT NULL DEFAULT '' COMMENT '密钥掩码提示（仅末4位）',
  `allowed_ips` varchar(1000) DEFAULT NULL COMMENT '可选 IP 白名单（逗号分隔；NULL 不限制）',
  `rate_limit_qps` int DEFAULT NULL COMMENT '每秒请求上限（NULL 用系统默认）',
  `concurrency_limit` int DEFAULT NULL COMMENT '并发上限（NULL 用系统默认）',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0启用 1停用）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
  PRIMARY KEY (`caller_id`) USING BTREE,
  UNIQUE KEY `uk_biz_ai_agent_caller_code` (`caller_code`) USING BTREE,
  UNIQUE KEY `uk_biz_ai_agent_caller_app_key` (`app_key`) USING BTREE,
  KEY `idx_biz_ai_agent_caller_status` (`status`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 智能体外部调用方表';

-- ----------------------------
-- 5、AI 智能体调用方授权表
-- ----------------------------
CREATE TABLE `biz_ai_agent_caller_agent` (
  `caller_agent_id` bigint NOT NULL COMMENT '调用方智能体授权ID',
  `caller_id` bigint NOT NULL COMMENT '调用方ID',
  `agent_id` bigint NOT NULL COMMENT '被授权可调用的智能体ID',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`caller_agent_id`) USING BTREE,
  UNIQUE KEY `uk_biz_ai_agent_caller_agent_pair` (`caller_id`, `agent_id`) USING BTREE,
  KEY `idx_biz_ai_agent_caller_agent_agent` (`agent_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 智能体调用方授权表';

-- ----------------------------
-- 6、AI 管理菜单与权限（挂在既有「AI 管理」目录 2112220000000000001 下）
-- ----------------------------
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000004, '智能体', 2112220000000000001, 3, 'agent', 'biz/ai/agent/index', null, 1, 0, 'C', '0', '0', 'ai:agent:list', 'list', 100, 1, '2026-12-22 00:00:00', null, null, 'AI 智能体定义管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000005, '调用方', 2112220000000000001, 4, 'caller', 'biz/ai/agent/caller/index', null, 1, 0, 'C', '0', '0', 'ai:agent:caller:list', 'people', 100, 1, '2026-12-22 00:00:00', null, null, 'AI 智能体外部调用方管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000006, '运行记录', 2112220000000000001, 5, 'agent-run', 'biz/ai/agent/run/index', null, 1, 0, 'C', '0', '0', 'ai:agent:list', 'log', 100, 1, '2026-12-22 00:00:00', null, null, 'AI 智能体运行记录菜单');

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003011, '智能体查询', 2112220000000000004, 1, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:query', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003012, '智能体新增', 2112220000000000004, 2, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:add', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003013, '智能体修改', 2112220000000000004, 3, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:edit', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003014, '智能体删除', 2112220000000000004, 4, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:remove', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003015, '智能体发布', 2112220000000000004, 5, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:publish', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003016, '智能体调试', 2112220000000000004, 6, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:debug', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003017, '运行内容查看', 2112220000000000004, 7, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:run:content', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003021, '调用方查询', 2112220000000000005, 1, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:caller:query', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003022, '调用方新增', 2112220000000000005, 2, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:caller:add', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003023, '调用方修改', 2112220000000000005, 3, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:caller:edit', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003024, '调用方删除', 2112220000000000005, 4, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:caller:remove', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003025, '调用方重置密钥', 2112220000000000005, 5, '', '', null, 1, 0, 'F', '0', '0', 'ai:agent:caller:reset', '#', 100, 1, '2026-12-22 00:00:00', null, null, '');

insert into sys_role_menu (role_id, menu_id) values
  (2, 2112220000000000004),
  (2, 2112220000000000005),
  (2, 2112220000000000006),
  (2, 2112220000000003011),
  (2, 2112220000000003012),
  (2, 2112220000000003013),
  (2, 2112220000000003014),
  (2, 2112220000000003015),
  (2, 2112220000000003016),
  (2, 2112220000000003017),
  (2, 2112220000000003021),
  (2, 2112220000000003022),
  (2, 2112220000000003023),
  (2, 2112220000000003024),
  (2, 2112220000000003025);
