-- ----------------------------
-- AI 模型定义与模型切换基础（PostgreSQL 版，对应 MySQL：script/sql/20261222_ai_model_definition.sql）
-- 2026-12-22
--
-- 内容：
--   1) 新增 3 张表：biz_ai_provider / biz_ai_model / biz_ai_model_scene；
--   2) 新增字典：biz_ai_status / biz_ai_provider_protocol / biz_ai_model_type / biz_ai_scene_code；
--   3) 新增「AI 管理」目录、模型供应商与模型管理菜单及按钮权限，并授予管理员角色。
-- 说明：本脚本为增量脚本，不修改 V5 全量基线；已初始化基线的空库与存量库均需执行。
-- 前置：先执行 script/sql/postgres/postgres_ry_vue_5.X.sql（应用库基线）。
-- 执行：psql -U root -d postgres -v ON_ERROR_STOP=1 -f script/sql/postgres/postgres_20261222_ai_model_definition.sql
-- ----------------------------

SET client_encoding = 'UTF8';

BEGIN;

-- ----------------------------
-- 1、AI 模型供应商接入配置表
-- ----------------------------
CREATE TABLE biz_ai_provider (
    provider_id              bigint         NOT NULL,
    provider_name            varchar(100)   NOT NULL,
    protocol                 varchar(32)    NOT NULL,
    base_url                 varchar(500)   NOT NULL,
    credential_ciphertext    text,
    credential_hint          varchar(64)    NOT NULL DEFAULT '',
    credential_key_version   varchar(64),
    config_json              text,
    status                   char(1)        NOT NULL DEFAULT '0',
    sort_order               integer        NOT NULL DEFAULT 0,
    remark                   varchar(500),
    create_dept              bigint,
    create_by                bigint,
    create_time              timestamp,
    update_by                bigint,
    update_time              timestamp,
    del_flag                 char(1)        NOT NULL DEFAULT '0',
    CONSTRAINT pk_biz_ai_provider PRIMARY KEY (provider_id)
);

COMMENT ON TABLE biz_ai_provider IS 'AI 模型供应商接入配置表';
COMMENT ON COLUMN biz_ai_provider.provider_id IS '供应商ID';
COMMENT ON COLUMN biz_ai_provider.provider_name IS '供应商名称（管理端展示）';
COMMENT ON COLUMN biz_ai_provider.protocol IS '协议/适配器类型（如 OPENAI_COMPATIBLE）';
COMMENT ON COLUMN biz_ai_provider.base_url IS '接口根地址（如 https://api.deepseek.com/v1，不含具体接口路径）';
COMMENT ON COLUMN biz_ai_provider.credential_ciphertext IS '凭据密文包（AES-256-GCM，包含 nonce、tag、密文；仅服务端读取）';
COMMENT ON COLUMN biz_ai_provider.credential_hint IS '凭据掩码提示（如 ****abcd，仅管理端展示）';
COMMENT ON COLUMN biz_ai_provider.credential_key_version IS '凭据加密主密钥版本（轮换用）';
COMMENT ON COLUMN biz_ai_provider.config_json IS '非敏感协议扩展配置（JSON，如 apiVersion、organization；禁止放密钥）';
COMMENT ON COLUMN biz_ai_provider.status IS '状态（0启用 1停用）';
COMMENT ON COLUMN biz_ai_provider.sort_order IS '显示顺序（升序）';
COMMENT ON COLUMN biz_ai_provider.remark IS '备注';
COMMENT ON COLUMN biz_ai_provider.create_dept IS '创建部门';
COMMENT ON COLUMN biz_ai_provider.create_by IS '创建者';
COMMENT ON COLUMN biz_ai_provider.create_time IS '创建时间';
COMMENT ON COLUMN biz_ai_provider.update_by IS '更新者';
COMMENT ON COLUMN biz_ai_provider.update_time IS '更新时间';
COMMENT ON COLUMN biz_ai_provider.del_flag IS '删除标志（0存在 1删除）';

CREATE INDEX idx_biz_ai_provider_status_sort ON biz_ai_provider (status, sort_order);

-- ----------------------------
-- 2、AI 模型定义表
-- ----------------------------
CREATE TABLE biz_ai_model (
    model_id                   bigint         NOT NULL,
    model_code                 varchar(64)    NOT NULL,
    model_name                 varchar(100)   NOT NULL,
    provider_id                bigint         NOT NULL,
    upstream_model             varchar(255)   NOT NULL,
    model_type                 varchar(20)    NOT NULL DEFAULT 'CHAT',
    supports_stream            boolean        NOT NULL DEFAULT true,
    supports_tool              boolean        NOT NULL DEFAULT false,
    supports_vision            boolean        NOT NULL DEFAULT false,
    supports_reasoning         boolean        NOT NULL DEFAULT false,
    supports_web_search        boolean        NOT NULL DEFAULT false,
    context_window             integer        NOT NULL,
    max_output_tokens          integer        NOT NULL,
    default_temperature        numeric(3,2),
    default_top_p              numeric(4,3),
    default_context_rounds     integer,
    description                varchar(500),
    status                     char(1)        NOT NULL DEFAULT '0',
    sort_order                 integer        NOT NULL DEFAULT 0,
    create_dept                bigint,
    create_by                  bigint,
    create_time                timestamp,
    update_by                  bigint,
    update_time                timestamp,
    del_flag                   char(1)        NOT NULL DEFAULT '0',
    CONSTRAINT pk_biz_ai_model PRIMARY KEY (model_id)
);

COMMENT ON TABLE biz_ai_model IS 'AI 模型定义表';
COMMENT ON COLUMN biz_ai_model.model_id IS '模型ID';
COMMENT ON COLUMN biz_ai_model.model_code IS '模型编码（对外稳定标识，创建后不可修改；如 deepseek-v3）';
COMMENT ON COLUMN biz_ai_model.model_name IS '模型展示名称（如 DeepSeek-V3）';
COMMENT ON COLUMN biz_ai_model.provider_id IS '供应商ID（逻辑关联 biz_ai_provider.provider_id）';
COMMENT ON COLUMN biz_ai_model.upstream_model IS '供应商侧模型标识（真正发给上游的模型名/部署名）';
COMMENT ON COLUMN biz_ai_model.model_type IS '模型类型（CHAT对话；预留 EMBEDDING 等）';
COMMENT ON COLUMN biz_ai_model.supports_stream IS '是否支持流式输出（0否 1是）';
COMMENT ON COLUMN biz_ai_model.supports_tool IS '是否支持工具调用（0否 1是）';
COMMENT ON COLUMN biz_ai_model.supports_vision IS '是否支持图片输入（0否 1是）';
COMMENT ON COLUMN biz_ai_model.supports_reasoning IS '是否支持深度思考/推理模式（0否 1是；本轮是否开启由会话请求控制）';
COMMENT ON COLUMN biz_ai_model.supports_web_search IS '是否支持联网搜索（0否 1是；本轮是否开启由会话请求控制）';
COMMENT ON COLUMN biz_ai_model.context_window IS '上下文窗口上限（token）';
COMMENT ON COLUMN biz_ai_model.max_output_tokens IS '模型允许的最大输出token数（硬上限，同时作为默认max_tokens）';
COMMENT ON COLUMN biz_ai_model.default_temperature IS '默认温度（NULL不下发；常见0~2，具体由协议校验）';
COMMENT ON COLUMN biz_ai_model.default_top_p IS '默认top_p（NULL不下发；常见0~1）';
COMMENT ON COLUMN biz_ai_model.default_context_rounds IS '默认携带历史轮数（一问一答算一轮；NULL表示仅按context_window控制）';
COMMENT ON COLUMN biz_ai_model.description IS '模型说明（客户端选择器可见）';
COMMENT ON COLUMN biz_ai_model.status IS '状态（0启用 1停用）';
COMMENT ON COLUMN biz_ai_model.sort_order IS '管理列表排序（升序）';
COMMENT ON COLUMN biz_ai_model.create_dept IS '创建部门';
COMMENT ON COLUMN biz_ai_model.create_by IS '创建者';
COMMENT ON COLUMN biz_ai_model.create_time IS '创建时间';
COMMENT ON COLUMN biz_ai_model.update_by IS '更新者';
COMMENT ON COLUMN biz_ai_model.update_time IS '更新时间';
COMMENT ON COLUMN biz_ai_model.del_flag IS '删除标志（0存在 1删除）';

CREATE UNIQUE INDEX uk_biz_ai_model_code ON biz_ai_model (model_code);
CREATE INDEX idx_biz_ai_model_provider ON biz_ai_model (provider_id);
CREATE INDEX idx_biz_ai_model_type_status_sort ON biz_ai_model (model_type, status, sort_order);

-- ----------------------------
-- 3、AI 模型场景挂载表
-- ----------------------------
CREATE TABLE biz_ai_model_scene (
    scene_model_id   bigint         NOT NULL,
    scene_code       varchar(64)    NOT NULL,
    model_id         bigint         NOT NULL,
    is_default       boolean        NOT NULL DEFAULT false,
    sort_order       integer        NOT NULL DEFAULT 0,
    create_dept      bigint,
    create_by        bigint,
    create_time      timestamp,
    update_by        bigint,
    update_time      timestamp,
    CONSTRAINT pk_biz_ai_model_scene PRIMARY KEY (scene_model_id)
);

COMMENT ON TABLE biz_ai_model_scene IS 'AI 模型场景挂载表（场景可选模型及默认模型）';
COMMENT ON COLUMN biz_ai_model_scene.scene_model_id IS '场景模型关联ID';
COMMENT ON COLUMN biz_ai_model_scene.scene_code IS '场景编码（client_chat客户端对话、agent智能体；由后端枚举维护）';
COMMENT ON COLUMN biz_ai_model_scene.model_id IS '模型ID（逻辑关联 biz_ai_model.model_id）';
COMMENT ON COLUMN biz_ai_model_scene.is_default IS '是否该场景默认模型（0否 1是；每个场景最多一个）';
COMMENT ON COLUMN biz_ai_model_scene.sort_order IS '场景内展示顺序（升序）';
COMMENT ON COLUMN biz_ai_model_scene.create_dept IS '创建部门';
COMMENT ON COLUMN biz_ai_model_scene.create_by IS '创建者';
COMMENT ON COLUMN biz_ai_model_scene.create_time IS '创建时间';
COMMENT ON COLUMN biz_ai_model_scene.update_by IS '更新者';
COMMENT ON COLUMN biz_ai_model_scene.update_time IS '更新时间';

CREATE UNIQUE INDEX uk_biz_ai_scene_model_pair ON biz_ai_model_scene (scene_code, model_id);
CREATE INDEX idx_biz_ai_scene_model_scene_sort ON biz_ai_model_scene (scene_code, sort_order);
CREATE INDEX idx_biz_ai_scene_model_model ON biz_ai_model_scene (model_id);

-- ----------------------------
-- 4、字典类型与字典数据
-- ----------------------------
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (30, 'AI 启用状态', 'biz_ai_status', 100, 1, '2026-12-22 00:00:00', NULL, NULL, 'AI 通用启停状态');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (31, 'AI 供应商协议', 'biz_ai_provider_protocol', 100, 1, '2026-12-22 00:00:00', NULL, NULL, 'AI 供应商协议/适配器类型');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (32, 'AI 模型类型', 'biz_ai_model_type', 100, 1, '2026-12-22 00:00:00', NULL, NULL, 'AI 模型类型（P1 仅对话模型）');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (33, 'AI 应用场景', 'biz_ai_scene_code', 100, 1, '2026-12-22 00:00:00', NULL, NULL, 'AI 模型可用场景');

insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (90, 0, '启用', '0', 'biz_ai_status', '', 'primary', 'Y', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '启用');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (91, 1, '停用', '1', 'biz_ai_status', '', 'danger', 'N', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '停用');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (92, 0, 'OpenAI 兼容协议', 'OPENAI_COMPATIBLE', 'biz_ai_provider_protocol', '', 'primary', 'Y', 100, 1, '2026-12-22 00:00:00', NULL, NULL, 'OpenAI 兼容协议');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (93, 0, '对话模型', 'CHAT', 'biz_ai_model_type', '', 'primary', 'Y', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '对话模型');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (94, 0, '客户端对话', 'client_chat', 'biz_ai_scene_code', '', 'primary', 'Y', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '客户端对话框');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (95, 1, '智能体', 'agent', 'biz_ai_scene_code', '', 'success', 'N', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '智能体');

-- ----------------------------
-- 5、AI 管理菜单与权限
-- ----------------------------
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000001, 'AI 管理', 0, 46, 'ai', NULL, '', 1, 0, 'M', '0', '0', '', 'model', 100, 1, '2026-12-22 00:00:00', NULL, NULL, 'AI 模型管理目录');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000002, '模型供应商', 2112220000000000001, 1, 'provider', 'biz/ai/provider/index', NULL, 1, 0, 'C', '0', '0', 'ai:provider:list', 'server', 100, 1, '2026-12-22 00:00:00', NULL, NULL, 'AI 模型供应商管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000003, '模型管理', 2112220000000000001, 2, 'model', 'biz/ai/model/index', NULL, 1, 0, 'C', '0', '0', 'ai:model:list', 'list', 100, 1, '2026-12-22 00:00:00', NULL, NULL, 'AI 模型定义管理菜单');

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000011, '模型供应商查询', 2112220000000000002, 1, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:provider:query', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000012, '模型供应商新增', 2112220000000000002, 2, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:provider:add', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000013, '模型供应商修改', 2112220000000000002, 3, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:provider:edit', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000014, '模型供应商删除', 2112220000000000002, 4, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:provider:remove', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000015, '模型供应商凭据', 2112220000000000002, 5, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:provider:credential', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000021, '模型查询', 2112220000000000003, 1, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:model:query', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000022, '模型新增', 2112220000000000003, 2, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:model:add', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000023, '模型修改', 2112220000000000003, 3, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:model:edit', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2112220000000000024, '模型删除', 2112220000000000003, 4, '', '', NULL, 1, 0, 'F', '0', '0', 'ai:model:remove', '#', 100, 1, '2026-12-22 00:00:00', NULL, NULL, '');

insert into sys_role_menu (role_id, menu_id) values
  (2, 2112220000000000001),
  (2, 2112220000000000002),
  (2, 2112220000000000003),
  (2, 2112220000000000011),
  (2, 2112220000000000012),
  (2, 2112220000000000013),
  (2, 2112220000000000014),
  (2, 2112220000000000015),
  (2, 2112220000000000021),
  (2, 2112220000000000022),
  (2, 2112220000000000023),
  (2, 2112220000000000024);

COMMIT;
