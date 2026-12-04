-- ----------------------------
-- AI 智能客服模块（2026-12-04）
--
-- 内容：
--   1) 5 张业务表：会话 / 消息 / 知识库文档 / 知识库切片 / AI 配置；
--   2) sys_config 只增加功能总开关 ai.enabled；
--   3) 兼容旧版：曾把 ai.base_url / ai.api_key 等写在 sys_config 的脚本版本，
--      本脚本会把存量参数迁到 biz_ai_config 默认行后删除这些参数（迁移段可重复执行）；
--   4) 菜单与权限点（AI 助手目录 + 智能对话 / AI 配置 / 知识库 3 个页面 + 8 个按钮），页面在 YueX-front 仓库。
--
-- 说明：
--   - 本脚本可重复执行：建表用 CREATE TABLE IF NOT EXISTS，参数/种子行按条件判重；
--   - 配置表主键不写死，取当前最大值 + 1，避免与存量库数据冲突；
--   - 密钥（api_key）以明文存 biz_ai_config，管理端「AI 配置」由 ai:config:* 权限点保护，
--     生产环境请只授予必要的管理员；需要更强保护时给该字段接 @EncryptField 或改走环境变量；
--   - 知识库内容请通过管理端录入，或执行 script/demo/20261204_ai_knowledge_demo.sql 导入演示数据。
-- ----------------------------

-- ----------------------------
-- 1、AI 会话表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `biz_ai_conversation` (
  `conversation_id` bigint NOT NULL COMMENT '会话ID',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `user_type` varchar(20) DEFAULT 'sys_user' COMMENT '用户类型（sys_user 管理端 / app_user 用户端）',
  `scene` varchar(50) DEFAULT 'default' COMMENT '使用场景（default / customer_service 等，决定用哪套 AI 配置）',
  `title` varchar(100) DEFAULT '' COMMENT '会话标题（取首条提问前 30 字）',
  `model` varchar(100) DEFAULT '' COMMENT '最近一次使用的模型',
  `message_count` int DEFAULT '0' COMMENT '消息条数（用户 + 助手）',
  `last_message_time` datetime DEFAULT NULL COMMENT '最后一条消息时间',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`conversation_id`) USING BTREE,
  KEY `idx_user_last` (`user_id`, `last_message_time`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 会话表';

-- ----------------------------
-- 2、AI 消息表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `biz_ai_message` (
  `message_id` bigint NOT NULL COMMENT '消息ID',
  `conversation_id` bigint NOT NULL COMMENT '会话ID',
  `role` varchar(20) NOT NULL DEFAULT 'user' COMMENT '角色（system / user / assistant）',
  `content` text COMMENT '消息内容',
  `status` char(1) DEFAULT '0' COMMENT '状态（0成功 1失败）',
  `error_msg` varchar(500) DEFAULT NULL COMMENT '失败原因（模型报错 / 客户端提前断开）',
  `model` varchar(100) DEFAULT '' COMMENT '实际使用的模型',
  `prompt_tokens` int DEFAULT '0' COMMENT '输入 token 数',
  `completion_tokens` int DEFAULT '0' COMMENT '输出 token 数',
  `total_tokens` int DEFAULT '0' COMMENT '总 token 数',
  `latency_ms` int DEFAULT '0' COMMENT '本次回答耗时（毫秒）',
  `ref_json` text COMMENT '知识库引用（JSON 数组，元素为 AiReferenceVo）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`message_id`) USING BTREE,
  KEY `idx_conversation_time` (`conversation_id`, `create_time`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 消息表';

-- ----------------------------
-- 3、AI 知识库文档表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `biz_ai_knowledge` (
  `knowledge_id` bigint NOT NULL COMMENT '知识ID',
  `title` varchar(200) NOT NULL COMMENT '标题（同时作为召回结果的引用标题）',
  `category` varchar(50) DEFAULT '' COMMENT '分类（自由文本，如登录认证、审批流程）',
  `content` mediumtext NOT NULL COMMENT '正文（保存时按段落切片）',
  `keywords` varchar(500) DEFAULT '' COMMENT '关键词（补充同义词，参与召回打分）',
  `chunk_count` int DEFAULT '0' COMMENT '切片数量（保存时重新计算）',
  `status` char(1) DEFAULT '0' COMMENT '状态（0启用 1停用）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`knowledge_id`) USING BTREE,
  KEY `idx_status_update` (`status`, `update_time`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 知识库文档表';

-- ----------------------------
-- 4、AI 知识库切片表（无逻辑删除：保存时物理删除重建）
-- ----------------------------
CREATE TABLE IF NOT EXISTS `biz_ai_knowledge_chunk` (
  `chunk_id` bigint NOT NULL COMMENT '切片ID',
  `knowledge_id` bigint NOT NULL COMMENT '所属知识ID',
  `chunk_index` int DEFAULT '0' COMMENT '切片序号（从 0 开始）',
  `title` varchar(200) DEFAULT '' COMMENT '知识标题（冗余，召回打分免联表）',
  `keywords` varchar(500) DEFAULT '' COMMENT '知识关键词（冗余，参与召回打分）',
  `content` text NOT NULL COMMENT '切片内容',
  `char_count` int DEFAULT '0' COMMENT '字符数',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`chunk_id`) USING BTREE,
  KEY `idx_knowledge` (`knowledge_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 知识库切片表';

-- ----------------------------
-- 5、AI 配置表（一场景一行；功能总开关仍在 sys_config 的 ai.enabled）
-- ----------------------------
CREATE TABLE IF NOT EXISTS `biz_ai_config` (
  `config_id` bigint NOT NULL COMMENT '配置ID',
  `config_name` varchar(100) NOT NULL COMMENT '配置名称（管理端展示用）',
  `scene` varchar(50) NOT NULL DEFAULT 'default' COMMENT '使用场景（对应对话请求 scene，同一场景只应有一条未删除配置）',
  `base_url` varchar(200) NOT NULL DEFAULT 'https://api.deepseek.com' COMMENT 'OpenAI 兼容服务地址（不带尾部斜杠）',
  `api_key` varchar(500) DEFAULT '' COMMENT '密钥（Bearer Token），明文存储，请限制该菜单权限',
  `model` varchar(100) DEFAULT 'deepseek-chat' COMMENT '模型名',
  `system_prompt` text COMMENT '系统提示词（为空时用内置默认提示词）',
  `temperature` decimal(3,2) DEFAULT '0.70' COMMENT '采样温度（0~2）',
  `max_tokens` int DEFAULT '1024' COMMENT '单次回答最大 token 数',
  `history_rounds` int DEFAULT '10' COMMENT '带入上下文的历史轮数（1 轮 = 1 问 + 1 答）',
  `request_timeout` int DEFAULT '120' COMMENT '调用模型超时时间（秒）',
  `rag_enabled` char(1) DEFAULT 'Y' COMMENT '知识库检索开关（Y是 N否，字典 sys_yes_no）',
  `rag_top_k` int DEFAULT '4' COMMENT '知识库召回条数',
  `rag_min_score` decimal(3,2) DEFAULT '0.25' COMMENT '知识库召回最低相关度（0~1）',
  `is_default` char(1) DEFAULT 'N' COMMENT '是否默认配置（Y是 N否；场景未命中时回落到默认配置）',
  `status` char(1) DEFAULT '0' COMMENT '状态（0启用 1停用，字典 sys_normal_disable）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`config_id`) USING BTREE,
  KEY `idx_scene_status` (`scene`, `status`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 配置表';

-- ----------------------------
-- 6、初始化默认配置（表为空时才插入，之后在管理端「AI 配置」维护）
-- ----------------------------
insert into biz_ai_config (config_id, config_name, scene, base_url, api_key, model, system_prompt, temperature, max_tokens, history_rounds, request_timeout, rag_enabled, rag_top_k, rag_min_score, is_default, status, remark, create_dept, create_by, create_time, update_by, update_time, del_flag)
select (select coalesce(max(config_id), 0) + 1 from biz_ai_config), '默认配置', 'default', 'https://api.deepseek.com', '', 'deepseek-chat',
'你是「YueX 管理系统」的智能客服助手，用简洁、友好的中文回答用户关于系统使用的提问。
要求：
1. 优先依据「知识库资料」回答；引用资料时不要改写菜单名、按钮名、数值和操作步骤；
2. 知识库没有覆盖的问题，如实说明，并建议联系人工客服或系统管理员，不要编造功能或操作路径；
3. 涉及账号、权限、数据安全的问题，提醒用户联系管理员处理；
4. 答案分点列出关键步骤，避免长篇大论。',
0.70, 1024, 10, 120, 'Y', 4, 0.25, 'Y', '0', '初始化默认配置', 100, 1, now(), null, null, '0'
from dual
where not exists (select 1 from biz_ai_config where del_flag = '0');

-- ----------------------------
-- 7、sys_config 仅保留功能总开关（默认关闭，配好密钥后再开启）
-- ----------------------------
insert into sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark)
select (select coalesce(max(config_id), 0) + 1 from sys_config), 'AI助手-功能开关', 'ai.enabled', 'false', 'Y', 100, 1, now(), null, null, 'true 开启，false 关闭；模型/密钥等参数在「AI 配置」菜单维护'
from dual where not exists (select 1 from sys_config where config_key = 'ai.enabled');

-- ----------------------------
-- 8、兼容旧版：把曾写在 sys_config 的 ai.* 参数迁到默认配置行，然后删除这些参数
--    对应参数不存在时自然为空操作，可重复执行
-- ----------------------------
update biz_ai_config c
    join sys_config s on s.config_key = 'ai.base_url'
set c.base_url = s.config_value
where c.scene = 'default' and s.config_value <> '';

update biz_ai_config c
    join sys_config s on s.config_key = 'ai.api_key'
set c.api_key = s.config_value
where c.scene = 'default' and s.config_value <> '';

update biz_ai_config c
    join sys_config s on s.config_key = 'ai.model'
set c.model = s.config_value
where c.scene = 'default' and s.config_value <> '';

update biz_ai_config c
    join sys_config s on s.config_key = 'ai.system_prompt'
set c.system_prompt = s.config_value
where c.scene = 'default' and s.config_value <> '';

update biz_ai_config c
    join sys_config s on s.config_key = 'ai.temperature'
set c.temperature = s.config_value
where c.scene = 'default' and s.config_value <> '';

update biz_ai_config c
    join sys_config s on s.config_key = 'ai.max_tokens'
set c.max_tokens = s.config_value
where c.scene = 'default' and s.config_value <> '';

update biz_ai_config c
    join sys_config s on s.config_key = 'ai.history_rounds'
set c.history_rounds = s.config_value
where c.scene = 'default' and s.config_value <> '';

update biz_ai_config c
    join sys_config s on s.config_key = 'ai.request_timeout'
set c.request_timeout = s.config_value
where c.scene = 'default' and s.config_value <> '';

update biz_ai_config c
    join sys_config s on s.config_key = 'ai.rag.enabled'
set c.rag_enabled = case when lower(s.config_value) in ('true', '1', 'y', 'yes') then 'Y' else 'N' end
where c.scene = 'default';

update biz_ai_config c
    join sys_config s on s.config_key = 'ai.rag.top_k'
set c.rag_top_k = s.config_value
where c.scene = 'default' and s.config_value <> '';

update biz_ai_config c
    join sys_config s on s.config_key = 'ai.rag.min_score'
set c.rag_min_score = s.config_value
where c.scene = 'default' and s.config_value <> '';

delete from sys_config
where config_key in ('ai.base_url', 'ai.api_key', 'ai.model', 'ai.system_prompt', 'ai.temperature',
                     'ai.max_tokens', 'ai.history_rounds', 'ai.request_timeout',
                     'ai.rag.enabled', 'ai.rag.top_k', 'ai.rag.min_score');

-- ----------------------------
-- 9、菜单与权限点（前端页面在 YueX-front/plus-ui/src/views/ai/ 下）
--    顶级目录「AI 助手」+ 3 个页面 + 8 个按钮权限；菜单ID 固定在高段，按 ID 判重可重复执行。
--    超级管理员天然可见；另授予「管理员」角色（role_id = 2）全部新菜单。
-- ----------------------------

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000001, 'AI 助手', 0, 52, 'ai', null, null, 1, 0, 'M', '0', '0', '', 'message', 100, 1, now(), null, null, 'AI 智能客服'
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000001);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000002, '智能对话', 920000000000000001, 1, 'chat', 'ai/chat/index', null, 1, 0, 'C', '0', '0', '', 'message', 100, 1, now(), null, null, 'AI 多轮对话（SSE 流式）'
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000002);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000003, 'AI 配置', 920000000000000001, 2, 'config', 'ai/config/index', null, 1, 0, 'C', '0', '0', 'ai:config:list', 'edit', 100, 1, now(), null, null, '模型/密钥/提示词/召回参数维护'
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000003);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000004, '知识库', 920000000000000001, 3, 'knowledge', 'ai/knowledge/index', null, 1, 0, 'C', '0', '0', 'ai:knowledge:list', 'documentation', 100, 1, now(), null, null, '智能客服知识文档与切片'
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000004);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000005, 'AI配置查询', 920000000000000003, 1, '#', '', null, 1, 0, 'F', '0', '0', 'ai:config:query', '#', 100, 1, now(), null, null, ''
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000005);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000006, 'AI配置新增', 920000000000000003, 2, '#', '', null, 1, 0, 'F', '0', '0', 'ai:config:add', '#', 100, 1, now(), null, null, ''
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000006);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000007, 'AI配置修改', 920000000000000003, 3, '#', '', null, 1, 0, 'F', '0', '0', 'ai:config:edit', '#', 100, 1, now(), null, null, ''
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000007);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000008, 'AI配置删除', 920000000000000003, 4, '#', '', null, 1, 0, 'F', '0', '0', 'ai:config:remove', '#', 100, 1, now(), null, null, ''
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000008);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000009, '知识库查询', 920000000000000004, 1, '#', '', null, 1, 0, 'F', '0', '0', 'ai:knowledge:query', '#', 100, 1, now(), null, null, ''
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000009);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000010, '知识库新增', 920000000000000004, 2, '#', '', null, 1, 0, 'F', '0', '0', 'ai:knowledge:add', '#', 100, 1, now(), null, null, ''
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000010);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000011, '知识库修改', 920000000000000004, 3, '#', '', null, 1, 0, 'F', '0', '0', 'ai:knowledge:edit', '#', 100, 1, now(), null, null, ''
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000011);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark)
select 920000000000000012, '知识库删除', 920000000000000004, 4, '#', '', null, 1, 0, 'F', '0', '0', 'ai:knowledge:remove', '#', 100, 1, now(), null, null, ''
from dual where not exists (select 1 from sys_menu where menu_id = 920000000000000012);

-- 「管理员」角色（role_id = 2）授予 AI 菜单与按钮；超级管理员无需授权
insert ignore into sys_role_menu (role_id, menu_id) values
(2, 920000000000000001), (2, 920000000000000002), (2, 920000000000000003), (2, 920000000000000004),
(2, 920000000000000005), (2, 920000000000000006), (2, 920000000000000007), (2, 920000000000000008),
(2, 920000000000000009), (2, 920000000000000010), (2, 920000000000000011), (2, 920000000000000012);

