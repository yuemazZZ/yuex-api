-- ----------------------------
-- AI 智能体定义、版本、运行记录、外部调用方（PostgreSQL 版，对应 MySQL：script/sql/20261222_ai_agent.sql）
-- 2026-12-22
--
-- 内容：
--   1) 新增 5 张表：biz_ai_agent / biz_ai_agent_version / biz_ai_agent_run /
--      biz_ai_agent_caller / biz_ai_agent_caller_agent；
--   2) 新增「AI 管理」下的智能体、调用方、运行记录菜单及按钮权限，并授予管理员角色。
-- 说明：本脚本为增量脚本，在既有 AI 增量（postgres_20261222_ai_model_definition.sql 等）之后执行。
-- 执行：psql -U root -d postgres -v ON_ERROR_STOP=1 -f script/sql/postgres/postgres_20261222_ai_agent.sql
-- ----------------------------

SET client_encoding = 'UTF8';

BEGIN;

-- ----------------------------
-- 1、AI 智能体定义表
-- ----------------------------
CREATE TABLE biz_ai_agent (
    agent_id               bigint         NOT NULL,
    agent_code             varchar(64)    NOT NULL,
    agent_name             varchar(100)   NOT NULL,
    description            varchar(500),
    icon                   varchar(255),
    status                 char(1)        NOT NULL DEFAULT '1',
    draft_version_id       bigint,
    published_version_id   bigint,
    sort_order             integer        NOT NULL DEFAULT 0,
    remark                 varchar(500),
    create_dept            bigint,
    create_by              bigint,
    create_time            timestamp,
    update_by              bigint,
    update_time            timestamp,
    del_flag               char(1)        NOT NULL DEFAULT '0',
    CONSTRAINT pk_biz_ai_agent PRIMARY KEY (agent_id)
);

COMMENT ON TABLE biz_ai_agent IS 'AI 智能体定义表';
COMMENT ON COLUMN biz_ai_agent.agent_id IS '智能体ID';
COMMENT ON COLUMN biz_ai_agent.agent_code IS '智能体编码（后端服务调用标识，创建后不可改，软删后不复用）';
COMMENT ON COLUMN biz_ai_agent.agent_name IS '智能体名称';
COMMENT ON COLUMN biz_ai_agent.description IS '智能体说明';
COMMENT ON COLUMN biz_ai_agent.icon IS '图标';
COMMENT ON COLUMN biz_ai_agent.status IS '状态（0启用 1停用；首次发布成功后置0）';
COMMENT ON COLUMN biz_ai_agent.draft_version_id IS '当前草稿版本ID（逻辑关联 biz_ai_agent_version.version_id）';
COMMENT ON COLUMN biz_ai_agent.published_version_id IS '当前已发布版本ID（NULL 表示从未发布）';
COMMENT ON COLUMN biz_ai_agent.sort_order IS '排序（升序）';
COMMENT ON COLUMN biz_ai_agent.remark IS '备注';
COMMENT ON COLUMN biz_ai_agent.create_dept IS '创建部门';
COMMENT ON COLUMN biz_ai_agent.create_by IS '创建者';
COMMENT ON COLUMN biz_ai_agent.create_time IS '创建时间';
COMMENT ON COLUMN biz_ai_agent.update_by IS '更新者';
COMMENT ON COLUMN biz_ai_agent.update_time IS '更新时间';
COMMENT ON COLUMN biz_ai_agent.del_flag IS '删除标志（0存在 1删除）';

CREATE UNIQUE INDEX uk_biz_ai_agent_code ON biz_ai_agent (agent_code);
CREATE INDEX idx_biz_ai_agent_status_sort ON biz_ai_agent (status, sort_order);
CREATE INDEX idx_biz_ai_agent_published_version ON biz_ai_agent (published_version_id);

-- ----------------------------
-- 2、AI 智能体版本快照表
-- ----------------------------
CREATE TABLE biz_ai_agent_version (
    version_id             bigint         NOT NULL,
    agent_id               bigint         NOT NULL,
    version_no             integer        NOT NULL,
    source_version_id      bigint,
    config_json            text           NOT NULL,
    change_log             varchar(500),
    publish_time           timestamp,
    publish_by             bigint,
    create_dept            bigint,
    create_by              bigint,
    create_time            timestamp,
    update_by              bigint,
    update_time            timestamp,
    CONSTRAINT pk_biz_ai_agent_version PRIMARY KEY (version_id)
);

COMMENT ON TABLE biz_ai_agent_version IS 'AI 智能体版本快照表';
COMMENT ON COLUMN biz_ai_agent_version.version_id IS '版本ID';
COMMENT ON COLUMN biz_ai_agent_version.agent_id IS '智能体ID（逻辑关联 biz_ai_agent.agent_id）';
COMMENT ON COLUMN biz_ai_agent_version.version_no IS '版本号（同一智能体从1递增）';
COMMENT ON COLUMN biz_ai_agent_version.source_version_id IS '来源版本ID（回滚/克隆时记录）';
COMMENT ON COLUMN biz_ai_agent_version.config_json IS '配置快照（受控 DTO 序列化；禁止放密钥）';
COMMENT ON COLUMN biz_ai_agent_version.change_log IS '变更说明';
COMMENT ON COLUMN biz_ai_agent_version.publish_time IS '发布时间（NULL 表示草稿；非空后快照不可再改）';
COMMENT ON COLUMN biz_ai_agent_version.publish_by IS '发布人';
COMMENT ON COLUMN biz_ai_agent_version.create_dept IS '创建部门';
COMMENT ON COLUMN biz_ai_agent_version.create_by IS '创建者';
COMMENT ON COLUMN biz_ai_agent_version.create_time IS '创建时间';
COMMENT ON COLUMN biz_ai_agent_version.update_by IS '更新者';
COMMENT ON COLUMN biz_ai_agent_version.update_time IS '更新时间';

CREATE UNIQUE INDEX uk_biz_ai_agent_version_no ON biz_ai_agent_version (agent_id, version_no);
CREATE INDEX idx_biz_ai_agent_version_agent ON biz_ai_agent_version (agent_id, version_no);

-- ----------------------------
-- 3、AI 智能体运行记录表
-- ----------------------------
CREATE TABLE biz_ai_agent_run (
    run_id                 bigint         NOT NULL,
    trace_id               varchar(64),
    agent_id               bigint         NOT NULL,
    agent_code             varchar(64)    NOT NULL,
    version_id             bigint         NOT NULL,
    version_no             integer        NOT NULL,
    caller_type            varchar(16)    NOT NULL,
    caller_id              bigint,
    caller_name            varchar(100),
    request_id             varchar(64),
    biz_key                varchar(100),
    model_code             varchar(64),
    model_name             varchar(100),
    provider_id            bigint,
    upstream_model         varchar(255),
    request_params_json    text,
    input_text             text,
    output_text            text,
    status                 varchar(16)    NOT NULL,
    error_code             varchar(64),
    error_msg              varchar(500),
    finish_reason          varchar(32),
    prompt_tokens          integer,
    completion_tokens      integer,
    total_tokens           integer,
    duration_ms            integer,
    start_time             timestamp      NOT NULL,
    finish_time            timestamp,
    create_by              bigint,
    create_time            timestamp      NOT NULL,
    CONSTRAINT pk_biz_ai_agent_run PRIMARY KEY (run_id)
);

COMMENT ON TABLE biz_ai_agent_run IS 'AI 智能体运行记录表';
COMMENT ON COLUMN biz_ai_agent_run.run_id IS '运行ID（接口返回时转字符串）';
COMMENT ON COLUMN biz_ai_agent_run.trace_id IS '链路追踪ID';
COMMENT ON COLUMN biz_ai_agent_run.agent_id IS '智能体ID';
COMMENT ON COLUMN biz_ai_agent_run.agent_code IS '智能体编码（冗余）';
COMMENT ON COLUMN biz_ai_agent_run.version_id IS '实际使用的版本ID';
COMMENT ON COLUMN biz_ai_agent_run.version_no IS '实际使用的版本号';
COMMENT ON COLUMN biz_ai_agent_run.caller_type IS '调用来源（SERVICE/HTTP/ADMIN_DEBUG）';
COMMENT ON COLUMN biz_ai_agent_run.caller_id IS '外部调用方ID（仅 HTTP）';
COMMENT ON COLUMN biz_ai_agent_run.caller_name IS '调用方标识';
COMMENT ON COLUMN biz_ai_agent_run.request_id IS '调用方请求ID（外部 HTTP 必填，用于幂等）';
COMMENT ON COLUMN biz_ai_agent_run.biz_key IS '调用方业务标识';
COMMENT ON COLUMN biz_ai_agent_run.model_code IS '实际使用模型编码';
COMMENT ON COLUMN biz_ai_agent_run.model_name IS '实际使用模型名称';
COMMENT ON COLUMN biz_ai_agent_run.provider_id IS '供应商ID';
COMMENT ON COLUMN biz_ai_agent_run.upstream_model IS '上游模型名快照';
COMMENT ON COLUMN biz_ai_agent_run.request_params_json IS '本次实际参数与开关快照';
COMMENT ON COLUMN biz_ai_agent_run.input_text IS '输入快照（仅 ADMIN_DEBUG 保存，截断）';
COMMENT ON COLUMN biz_ai_agent_run.output_text IS '输出快照（仅 ADMIN_DEBUG 保存，截断）';
COMMENT ON COLUMN biz_ai_agent_run.status IS '运行状态（RUNNING/SUCCESS/FAILED）';
COMMENT ON COLUMN biz_ai_agent_run.error_code IS '错误码';
COMMENT ON COLUMN biz_ai_agent_run.error_msg IS '错误信息（脱敏、截断）';
COMMENT ON COLUMN biz_ai_agent_run.finish_reason IS '模型结束原因';
COMMENT ON COLUMN biz_ai_agent_run.prompt_tokens IS '输入 token 数';
COMMENT ON COLUMN biz_ai_agent_run.completion_tokens IS '输出 token 数';
COMMENT ON COLUMN biz_ai_agent_run.total_tokens IS '合计 token 数';
COMMENT ON COLUMN biz_ai_agent_run.duration_ms IS '端到端耗时（毫秒）';
COMMENT ON COLUMN biz_ai_agent_run.start_time IS '开始时间';
COMMENT ON COLUMN biz_ai_agent_run.finish_time IS '结束时间';
COMMENT ON COLUMN biz_ai_agent_run.create_by IS '创建者（管理员调试时记用户ID）';
COMMENT ON COLUMN biz_ai_agent_run.create_time IS '记录时间';

CREATE INDEX idx_biz_ai_agent_run_agent_time ON biz_ai_agent_run (agent_id, create_time);
CREATE INDEX idx_biz_ai_agent_run_code_time ON biz_ai_agent_run (agent_code, create_time);
CREATE INDEX idx_biz_ai_agent_run_caller_time ON biz_ai_agent_run (caller_id, create_time);
CREATE INDEX idx_biz_ai_agent_run_biz_key ON biz_ai_agent_run (biz_key);
CREATE INDEX idx_biz_ai_agent_run_trace ON biz_ai_agent_run (trace_id);
CREATE INDEX idx_biz_ai_agent_run_request ON biz_ai_agent_run (request_id);

-- ----------------------------
-- 4、AI 智能体外部调用方表
-- ----------------------------
CREATE TABLE biz_ai_agent_caller (
    caller_id              bigint         NOT NULL,
    caller_code            varchar(64)    NOT NULL,
    caller_name            varchar(100)   NOT NULL,
    app_key                varchar(64)    NOT NULL,
    secret_ciphertext      text           NOT NULL,
    secret_hint            varchar(16)    NOT NULL DEFAULT '',
    allowed_ips            varchar(1000),
    rate_limit_qps         integer,
    concurrency_limit      integer,
    status                 char(1)        NOT NULL DEFAULT '0',
    remark                 varchar(500),
    create_dept            bigint,
    create_by              bigint,
    create_time            timestamp,
    update_by              bigint,
    update_time            timestamp,
    del_flag               char(1)        NOT NULL DEFAULT '0',
    CONSTRAINT pk_biz_ai_agent_caller PRIMARY KEY (caller_id)
);

COMMENT ON TABLE biz_ai_agent_caller IS 'AI 智能体外部调用方表';
COMMENT ON COLUMN biz_ai_agent_caller.caller_id IS '调用方ID';
COMMENT ON COLUMN biz_ai_agent_caller.caller_code IS '调用方编码（唯一）';
COMMENT ON COLUMN biz_ai_agent_caller.caller_name IS '调用方名称';
COMMENT ON COLUMN biz_ai_agent_caller.app_key IS 'AppKey（请求标识，全局唯一）';
COMMENT ON COLUMN biz_ai_agent_caller.secret_ciphertext IS '签名密钥密文（AES-256-GCM，AAD 绑定 callerId）';
COMMENT ON COLUMN biz_ai_agent_caller.secret_hint IS '密钥掩码提示（仅末4位）';
COMMENT ON COLUMN biz_ai_agent_caller.allowed_ips IS '可选 IP 白名单（逗号分隔；NULL 不限制）';
COMMENT ON COLUMN biz_ai_agent_caller.rate_limit_qps IS '每秒请求上限（NULL 用系统默认）';
COMMENT ON COLUMN biz_ai_agent_caller.concurrency_limit IS '并发上限（NULL 用系统默认）';
COMMENT ON COLUMN biz_ai_agent_caller.status IS '状态（0启用 1停用）';
COMMENT ON COLUMN biz_ai_agent_caller.remark IS '备注';
COMMENT ON COLUMN biz_ai_agent_caller.create_dept IS '创建部门';
COMMENT ON COLUMN biz_ai_agent_caller.create_by IS '创建者';
COMMENT ON COLUMN biz_ai_agent_caller.create_time IS '创建时间';
COMMENT ON COLUMN biz_ai_agent_caller.update_by IS '更新者';
COMMENT ON COLUMN biz_ai_agent_caller.update_time IS '更新时间';
COMMENT ON COLUMN biz_ai_agent_caller.del_flag IS '删除标志（0存在 1删除）';

CREATE UNIQUE INDEX uk_biz_ai_agent_caller_code ON biz_ai_agent_caller (caller_code);
CREATE UNIQUE INDEX uk_biz_ai_agent_caller_app_key ON biz_ai_agent_caller (app_key);
CREATE INDEX idx_biz_ai_agent_caller_status ON biz_ai_agent_caller (status);

-- ----------------------------
-- 5、AI 智能体调用方授权表
-- ----------------------------
CREATE TABLE biz_ai_agent_caller_agent (
    caller_agent_id        bigint         NOT NULL,
    caller_id              bigint         NOT NULL,
    agent_id               bigint         NOT NULL,
    create_dept            bigint,
    create_by              bigint,
    create_time            timestamp,
    update_by              bigint,
    update_time            timestamp,
    CONSTRAINT pk_biz_ai_agent_caller_agent PRIMARY KEY (caller_agent_id)
);

COMMENT ON TABLE biz_ai_agent_caller_agent IS 'AI 智能体调用方授权表';
COMMENT ON COLUMN biz_ai_agent_caller_agent.caller_agent_id IS '调用方智能体授权ID';
COMMENT ON COLUMN biz_ai_agent_caller_agent.caller_id IS '调用方ID';
COMMENT ON COLUMN biz_ai_agent_caller_agent.agent_id IS '被授权可调用的智能体ID';
COMMENT ON COLUMN biz_ai_agent_caller_agent.create_dept IS '创建部门';
COMMENT ON COLUMN biz_ai_agent_caller_agent.create_by IS '创建者';
COMMENT ON COLUMN biz_ai_agent_caller_agent.create_time IS '创建时间';
COMMENT ON COLUMN biz_ai_agent_caller_agent.update_by IS '更新者';
COMMENT ON COLUMN biz_ai_agent_caller_agent.update_time IS '更新时间';

CREATE UNIQUE INDEX uk_biz_ai_agent_caller_agent_pair ON biz_ai_agent_caller_agent (caller_id, agent_id);
CREATE INDEX idx_biz_ai_agent_caller_agent_agent ON biz_ai_agent_caller_agent (agent_id);

-- ----------------------------
-- 6、AI 管理菜单与权限（挂在既有「AI 管理」目录 2112220000000000001 下）
-- ----------------------------
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000004, '智能体', 2112220000000000001, 3, 'agent', 'biz/ai/agent/index', NULL, 1, 0, 'C', '0', '0', 'ai:agent:list', 'list', 100, 1, '2026-12-22 00:00:00', NULL, NULL, 'AI 智能体定义管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000005, '调用方', 2112220000000000001, 4, 'caller', 'biz/ai/agent/caller/index', NULL, 1, 0, 'C', '0', '0', 'ai:agent:caller:list', 'people', 100, 1, '2026-12-22 00:00:00', NULL, NULL, 'AI 智能体外部调用方管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000006, '运行记录', 2112220000000000001, 5, 'agent-run', 'biz/ai/agent/run/index', NULL, 1, 0, 'C', '0', '0', 'ai:agent:list', 'log', 100, 1, '2026-12-22 00:00:00', NULL, NULL, 'AI 智能体运行记录菜单');

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003011, '智能体查询', 2112220000000000004, 1, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:query', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003012, '智能体新增', 2112220000000000004, 2, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:add', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003013, '智能体修改', 2112220000000000004, 3, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:edit', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003014, '智能体删除', 2112220000000000004, 4, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:remove', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003015, '智能体发布', 2112220000000000004, 5, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:publish', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003016, '智能体调试', 2112220000000000004, 6, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:debug', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003017, '运行内容查看', 2112220000000000004, 7, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:run:content', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003021, '调用方查询', 2112220000000000005, 1, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:caller:query', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003022, '调用方新增', 2112220000000000005, 2, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:caller:add', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003023, '调用方修改', 2112220000000000005, 3, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:caller:edit', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003024, '调用方删除', 2112220000000000005, 4, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:caller:remove', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000003025, '调用方重置密钥', 2112220000000000005, 5, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:agent:caller:reset', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');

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

COMMIT;
