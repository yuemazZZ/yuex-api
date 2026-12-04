-- ----------------------------
-- YueX 安全生产管理系统 —— 全量安装脚本（MySQL 8.0，main 分支）
-- 基线版本：V5（2026-12-04 整理）
-- 内容：main 分支所需全部 39 张表结构（已折叠 V2 之后的全部增量脚本）；
--       种子数据只保留最基础系统数据：根部门 100、admin 用户、超级管理员/管理员/散户角色，
--       以及通用菜单/字典/参数/OSS/客户端/常用功能配置、AI 初始配置；不含业务数据与演示数据。
-- 已折叠增量：20261021 流程条目判定表、20261026 流程节点 pick_assignee、
--             20261117 移动端版本策略参数 app.version、20261127 初始密码强制修改开关、
--             20261203 清理死菜单并内置管理员/散户角色、多级配置 config_key、
--             20261204 AI 智能客服（5 张 biz_ai_* 表 + ai.enabled 开关 + AI 助手菜单权限）。
-- 不含日志类与运行态数据：sys_oper_log / sys_logininfor / sys_oss / gen_table / gen_table_column。
-- SnailJob 调度表另见 ry_job.sql。
-- 本脚本用于「空库首次安装」；后续结构变更仍按 script/sql/20YYMMDD_*.sql 增量脚本演进。
-- 演示数据统一见 script/demo/20261204_demo.sql（独立文件，勿在生产执行）。
-- ----------------------------

SET NAMES utf8mb4;

-- ----------------------------
-- 1、社会化关系表
-- ----------------------------
CREATE TABLE `sys_social` (
  `id` bigint NOT NULL COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `auth_id` varchar(255) NOT NULL COMMENT '平台+平台唯一id',
  `source` varchar(255) NOT NULL COMMENT '用户来源',
  `open_id` varchar(255) DEFAULT NULL COMMENT '平台编号唯一id',
  `user_name` varchar(30) NOT NULL COMMENT '登录账号',
  `nick_name` varchar(30) DEFAULT '' COMMENT '用户昵称',
  `email` varchar(255) DEFAULT '' COMMENT '用户邮箱',
  `avatar` varchar(500) DEFAULT '' COMMENT '头像地址',
  `access_token` varchar(2000) NOT NULL COMMENT '用户的授权令牌',
  `expire_in` int DEFAULT NULL COMMENT '用户的授权令牌的有效期，部分平台可能没有',
  `refresh_token` varchar(255) DEFAULT NULL COMMENT '刷新令牌，部分平台可能没有',
  `access_code` varchar(2000) DEFAULT NULL COMMENT '平台的授权信息，部分平台可能没有',
  `union_id` varchar(255) DEFAULT NULL COMMENT '用户的 unionid',
  `scope` varchar(255) DEFAULT NULL COMMENT '授予的权限，部分平台可能没有',
  `token_type` varchar(255) DEFAULT NULL COMMENT '个别平台的授权信息，部分平台可能没有',
  `id_token` varchar(2000) DEFAULT NULL COMMENT 'id token，部分平台可能没有',
  `mac_algorithm` varchar(255) DEFAULT NULL COMMENT '小米平台用户的附带属性，部分平台可能没有',
  `mac_key` varchar(255) DEFAULT NULL COMMENT '小米平台用户的附带属性，部分平台可能没有',
  `code` varchar(255) DEFAULT NULL COMMENT '用户的授权code，部分平台可能没有',
  `oauth_token` varchar(255) DEFAULT NULL COMMENT 'Twitter平台用户的附带属性，部分平台可能没有',
  `oauth_token_secret` varchar(255) DEFAULT NULL COMMENT 'Twitter平台用户的附带属性，部分平台可能没有',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='社会化关系表';

-- ----------------------------
-- 2、部门表
-- ----------------------------
CREATE TABLE `sys_dept` (
  `dept_id` bigint NOT NULL COMMENT '部门id',
  `parent_id` bigint DEFAULT '0' COMMENT '父部门id',
  `ancestors` varchar(500) DEFAULT '' COMMENT '祖级列表',
  `dept_name` varchar(30) DEFAULT '' COMMENT '部门名称',
  `dept_category` varchar(100) DEFAULT NULL COMMENT '部门类别编码',
  `order_num` int DEFAULT '0' COMMENT '显示顺序',
  `leader` bigint DEFAULT NULL COMMENT '负责人',
  `phone` varchar(11) DEFAULT NULL COMMENT '联系电话',
  `email` varchar(50) DEFAULT NULL COMMENT '邮箱',
  `status` char(1) DEFAULT '0' COMMENT '部门状态（0正常 1停用）',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`dept_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='部门表';

-- ----------------------------
-- 初始化-部门表数据
-- ----------------------------
insert into sys_dept (dept_id, parent_id, ancestors, dept_name, dept_category, order_num, leader, phone, email, status, del_flag, create_dept, create_by, create_time, update_by, update_time) values (100, 0, '0', 'XXX科技', null, 0, null, '15888888888', 'xxx@qq.com', '0', '0', 100, 1, '2026-08-12 11:31:10', null, null);

-- ----------------------------
-- 3、用户信息表
-- ----------------------------
CREATE TABLE `sys_user` (
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `dept_id` bigint DEFAULT NULL COMMENT '部门ID',
  `user_name` varchar(30) NOT NULL COMMENT '用户账号',
  `nick_name` varchar(30) NOT NULL COMMENT '用户昵称',
  `user_type` varchar(10) DEFAULT 'app_user' COMMENT '用户类型（sys_user本企业用户/app_user散户）',
  `email` varchar(50) DEFAULT '' COMMENT '用户邮箱',
  `phonenumber` varchar(11) DEFAULT '' COMMENT '手机号码',
  `sex` char(1) DEFAULT '2' COMMENT '用户性别（0男 1女 2未知）',
  `avatar` bigint DEFAULT NULL COMMENT '头像地址',
  `password` varchar(100) DEFAULT '' COMMENT '密码',
  `status` char(1) DEFAULT '0' COMMENT '账号状态（0正常 1停用）',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `login_ip` varchar(128) DEFAULT '' COMMENT '最后登录IP',
  `login_date` datetime DEFAULT NULL COMMENT '最后登录时间',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`user_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='用户信息表';

-- ----------------------------
-- 初始化-用户信息表数据
-- ----------------------------
insert into sys_user (user_id, dept_id, user_name, nick_name, user_type, email, phonenumber, sex, avatar, password, status, del_flag, login_ip, login_date, create_dept, create_by, create_time, update_by, update_time, remark) values (1, 100, 'admin', '超管', 'sys_user', 'admin@example.com', '15888888888', '1', null, '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '0', '0', null, null, 100, 1, '2026-08-12 11:31:10', null, null, '管理员');

-- ----------------------------
-- 4、岗位信息表
-- ----------------------------
CREATE TABLE `sys_post` (
  `post_id` bigint NOT NULL COMMENT '岗位ID',
  `dept_id` bigint NOT NULL COMMENT '部门id',
  `post_code` varchar(64) NOT NULL COMMENT '岗位编码',
  `post_category` varchar(100) DEFAULT NULL COMMENT '岗位类别编码',
  `post_name` varchar(50) NOT NULL COMMENT '岗位名称',
  `post_sort` int NOT NULL COMMENT '显示顺序',
  `status` char(1) NOT NULL COMMENT '状态（0正常 1停用）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`post_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='岗位信息表';

-- ----------------------------
-- 初始化-岗位信息表数据
-- ----------------------------
insert into sys_post (post_id, dept_id, post_code, post_category, post_name, post_sort, status, create_dept, create_by, create_time, update_by, update_time, remark) values (1, 100, 'ceo', null, '董事长', 1, '0', 100, 1, '2026-08-12 11:31:10', null, null, '');
insert into sys_post (post_id, dept_id, post_code, post_category, post_name, post_sort, status, create_dept, create_by, create_time, update_by, update_time, remark) values (2, 100, 'se', null, '项目经理', 2, '0', 100, 1, '2026-08-12 11:31:10', null, null, '');
insert into sys_post (post_id, dept_id, post_code, post_category, post_name, post_sort, status, create_dept, create_by, create_time, update_by, update_time, remark) values (3, 100, 'hr', null, '人力资源', 3, '0', 100, 1, '2026-08-12 11:31:10', null, null, '');
insert into sys_post (post_id, dept_id, post_code, post_category, post_name, post_sort, status, create_dept, create_by, create_time, update_by, update_time, remark) values (4, 100, 'user', null, '普通员工', 4, '0', 100, 1, '2026-08-12 11:31:10', null, null, '');

-- ----------------------------
-- 5、角色信息表
-- ----------------------------
CREATE TABLE `sys_role` (
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `role_name` varchar(30) NOT NULL COMMENT '角色名称',
  `role_key` varchar(100) NOT NULL COMMENT '角色权限字符串',
  `role_sort` int NOT NULL COMMENT '显示顺序',
  `data_scope` char(1) DEFAULT '1' COMMENT '数据范围（1：全部数据权限 2：自定数据权限 3：本部门数据权限 4：本部门及以下数据权限 5：仅本人数据权限 6：部门及以下或本人数据权限）',
  `menu_check_strictly` tinyint(1) DEFAULT '1' COMMENT '菜单树选择项是否关联显示',
  `dept_check_strictly` tinyint(1) DEFAULT '1' COMMENT '部门树选择项是否关联显示',
  `status` char(1) NOT NULL COMMENT '角色状态（0正常 1停用）',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`role_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='角色信息表';

-- ----------------------------
-- 初始化-角色信息表数据
-- ----------------------------
insert into sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_dept, create_by, create_time, update_by, update_time, remark) values (1, '超级管理员', 'superadmin', 1, '1', 1, 1, '0', '0', 100, 1, '2026-08-12 11:31:11', null, null, '超级管理员');
insert into sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_dept, create_by, create_time, update_by, update_time, remark) values (2, '管理员', 'admin', 2, '1', 1, 1, '0', '0', 100, 1, '2026-12-03 14:50:00', null, null, '默认管理员角色（拥有全部菜单权限，菜单增删改仍仅超级管理员可操作）');
insert into sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_dept, create_by, create_time, update_by, update_time, remark) values (3, '散户', 'app_user', 3, '5', 1, 1, '0', '0', 100, 1, '2026-12-03 14:50:00', null, null, '散户默认角色（用户端注册自动授予，不分配菜单）');

-- ----------------------------
-- 6、菜单权限表
-- ----------------------------
CREATE TABLE `sys_menu` (
  `menu_id` bigint NOT NULL COMMENT '菜单ID',
  `menu_name` varchar(50) NOT NULL COMMENT '菜单名称',
  `parent_id` bigint DEFAULT '0' COMMENT '父菜单ID',
  `order_num` int DEFAULT '0' COMMENT '显示顺序',
  `path` varchar(200) DEFAULT '' COMMENT '路由地址',
  `component` varchar(255) DEFAULT NULL COMMENT '组件路径',
  `query_param` varchar(255) DEFAULT NULL COMMENT '路由参数',
  `is_frame` int DEFAULT '1' COMMENT '是否为外链（0是 1否）',
  `is_cache` int DEFAULT '0' COMMENT '是否缓存（0缓存 1不缓存）',
  `menu_type` char(1) DEFAULT '' COMMENT '菜单类型（M目录 C菜单 F按钮）',
  `visible` char(1) DEFAULT '0' COMMENT '显示状态（0显示 1隐藏）',
  `status` char(1) DEFAULT '0' COMMENT '菜单状态（0正常 1停用）',
  `perms` varchar(100) DEFAULT NULL COMMENT '权限标识',
  `icon` varchar(100) DEFAULT '#' COMMENT '菜单图标',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT '' COMMENT '备注',
  PRIMARY KEY (`menu_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='菜单权限表';

-- ----------------------------
-- 初始化-菜单权限表数据
-- ----------------------------
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1, '系统管理', 0, 48, 'system', null, '', 1, 0, 'M', '0', '0', '', 'system', 100, 1, '2026-08-12 11:31:11', 1, '2026-09-07 17:14:04', '系统管理目录');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2, '系统监控', 0, 49, 'monitor', null, '', 1, 0, 'M', '0', '0', '', 'monitor', 100, 1, '2026-08-12 11:31:11', 1, '2026-09-07 17:13:48', '系统监控目录');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (3, '系统工具', 0, 50, 'tool', null, '', 1, 0, 'M', '0', '0', '', 'tool', 100, 1, '2026-08-12 11:31:11', 1, '2026-09-07 17:12:59', '系统工具目录');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (5, '测试菜单', 0, 51, 'demo', null, '', 1, 0, 'M', '1', '1', '', 'star', 100, 1, '2026-08-12 11:31:11', 1, '2026-09-07 17:13:14', '测试菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (100, '用户管理', 1, 1, 'user', 'system/user/index', '', 1, 0, 'C', '0', '0', 'system:user:list', 'user', 100, 1, '2026-08-12 11:31:11', null, null, '用户管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (101, '角色管理', 1, 2, 'role', 'system/role/index', '', 1, 0, 'C', '0', '0', 'system:role:list', 'peoples', 100, 1, '2026-08-12 11:31:11', null, null, '角色管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (102, '菜单管理', 1, 3, 'menu', 'system/menu/index', '', 1, 0, 'C', '0', '0', 'system:menu:list', 'tree-table', 100, 1, '2026-08-12 11:31:11', null, null, '菜单管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (103, '部门管理', 1, 4, 'dept', 'system/dept/index', '', 1, 0, 'C', '0', '0', 'system:dept:list', 'tree', 100, 1, '2026-08-12 11:31:11', null, null, '部门管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (104, '岗位管理', 1, 5, 'post', 'system/post/index', '', 1, 0, 'C', '0', '0', 'system:post:list', 'post', 100, 1, '2026-08-12 11:31:11', null, null, '岗位管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (105, '字典管理', 1, 6, 'dict', 'system/dict/index', '', 1, 0, 'C', '0', '0', 'system:dict:list', 'dict', 100, 1, '2026-08-12 11:31:11', null, null, '字典管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (106, '参数设置', 1, 7, 'config', 'system/config/index', '', 1, 0, 'C', '0', '0', 'system:config:list', 'edit', 100, 1, '2026-08-12 11:31:11', null, null, '参数设置菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (107, '通知公告', 1, 8, 'notice', 'system/notice/index', '', 1, 0, 'C', '0', '1', 'system:notice:list', 'message', 100, 1, '2026-08-12 11:31:11', 1, '2026-09-13 17:45:14', '通知公告菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (108, '日志管理', 1, 9, 'log', '', '', 1, 0, 'M', '0', '0', '', 'log', 100, 1, '2026-08-12 11:31:11', null, null, '日志管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (109, '在线用户', 2, 1, 'online', 'monitor/online/index', '', 1, 0, 'C', '0', '0', 'monitor:online:list', 'online', 100, 1, '2026-08-12 11:31:11', null, null, '在线用户菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (113, '缓存监控', 2, 5, 'cache', 'monitor/cache/index', '', 1, 0, 'C', '0', '0', 'monitor:cache:list', 'redis', 100, 1, '2026-08-12 11:31:11', null, null, '缓存监控菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (115, '代码生成', 3, 2, 'gen', 'tool/gen/index', '', 1, 0, 'C', '0', '0', 'tool:gen:list', 'code', 100, 1, '2026-08-12 11:31:11', null, null, '代码生成菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (116, '修改生成配置', 3, 2, 'gen-edit/index/:tableId', 'tool/gen/editTable', '', 1, 1, 'C', '1', '0', 'tool:gen:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '/tool/gen');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (117, 'Admin监控', 2, 5, 'Admin', 'monitor/admin/index', '', 1, 0, 'C', '0', '0', 'monitor:admin:list', 'dashboard', 100, 1, '2026-08-12 11:31:11', null, null, 'Admin监控菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (118, '文件管理', 1, 10, 'oss', 'system/oss/index', '', 1, 0, 'C', '0', '0', 'system:oss:list', 'upload', 100, 1, '2026-08-12 11:31:11', null, null, '文件管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (120, '任务调度中心', 2, 6, 'snailjob', 'monitor/snailjob/index', '', 1, 0, 'C', '0', '0', 'monitor:snailjob:list', 'job', 100, 1, '2026-08-12 11:31:11', null, null, 'SnailJob控制台菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (123, '客户端管理', 1, 11, 'client', 'system/client/index', '', 1, 0, 'C', '0', '0', 'system:client:list', 'international', 100, 1, '2026-08-12 11:31:11', null, null, '客户端管理菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (130, '分配用户', 1, 2, 'role-auth/user/:roleId', 'system/role/authUser', '', 1, 1, 'C', '1', '0', 'system:role:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '/system/role');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (131, '分配角色', 1, 1, 'user-auth/role/:userId', 'system/user/authRole', '', 1, 1, 'C', '1', '0', 'system:user:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '/system/user');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (133, '文件配置管理', 1, 10, 'oss-config/index', 'system/oss/config', '', 1, 1, 'C', '1', '0', 'system:ossConfig:list', '#', 100, 1, '2026-08-12 11:31:11', null, null, '/system/oss');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (500, '操作日志', 108, 1, 'operlog', 'monitor/operlog/index', '', 1, 0, 'C', '0', '0', 'monitor:operlog:list', 'form', 100, 1, '2026-08-12 11:31:11', null, null, '操作日志菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (501, '登录日志', 108, 2, 'logininfor', 'monitor/logininfor/index', '', 1, 0, 'C', '0', '0', 'monitor:logininfor:list', 'logininfor', 100, 1, '2026-08-12 11:31:11', null, null, '登录日志菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1001, '用户查询', 100, 1, '', '', '', 1, 0, 'F', '0', '0', 'system:user:query', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1002, '用户新增', 100, 2, '', '', '', 1, 0, 'F', '0', '0', 'system:user:add', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1003, '用户修改', 100, 3, '', '', '', 1, 0, 'F', '0', '0', 'system:user:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1004, '用户删除', 100, 4, '', '', '', 1, 0, 'F', '0', '0', 'system:user:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1005, '用户导出', 100, 5, '', '', '', 1, 0, 'F', '0', '0', 'system:user:export', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1006, '用户导入', 100, 6, '', '', '', 1, 0, 'F', '0', '0', 'system:user:import', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1007, '重置密码', 100, 7, '', '', '', 1, 0, 'F', '0', '0', 'system:user:resetPwd', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1008, '角色查询', 101, 1, '', '', '', 1, 0, 'F', '0', '0', 'system:role:query', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1009, '角色新增', 101, 2, '', '', '', 1, 0, 'F', '0', '0', 'system:role:add', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1010, '角色修改', 101, 3, '', '', '', 1, 0, 'F', '0', '0', 'system:role:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1011, '角色删除', 101, 4, '', '', '', 1, 0, 'F', '0', '0', 'system:role:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1012, '角色导出', 101, 5, '', '', '', 1, 0, 'F', '0', '0', 'system:role:export', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1013, '菜单查询', 102, 1, '', '', '', 1, 0, 'F', '0', '0', 'system:menu:query', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1014, '菜单新增', 102, 2, '', '', '', 1, 0, 'F', '0', '0', 'system:menu:add', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1015, '菜单修改', 102, 3, '', '', '', 1, 0, 'F', '0', '0', 'system:menu:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1016, '菜单删除', 102, 4, '', '', '', 1, 0, 'F', '0', '0', 'system:menu:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1017, '部门查询', 100, 1, '', '', '', 1, 0, 'F', '0', '0', 'system:dept:query', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1018, '部门新增', 103, 2, '', '', '', 1, 0, 'F', '0', '0', 'system:dept:add', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1019, '部门修改', 103, 3, '', '', '', 1, 0, 'F', '0', '0', 'system:dept:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1020, '部门删除', 103, 4, '', '', '', 1, 0, 'F', '0', '0', 'system:dept:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1021, '岗位查询', 104, 1, '', '', '', 1, 0, 'F', '0', '0', 'system:post:query', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1022, '岗位新增', 104, 2, '', '', '', 1, 0, 'F', '0', '0', 'system:post:add', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1023, '岗位修改', 104, 3, '', '', '', 1, 0, 'F', '0', '0', 'system:post:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1024, '岗位删除', 104, 4, '', '', '', 1, 0, 'F', '0', '0', 'system:post:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1025, '岗位导出', 104, 5, '', '', '', 1, 0, 'F', '0', '0', 'system:post:export', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1026, '字典查询', 105, 1, '#', '', '', 1, 0, 'F', '0', '0', 'system:dict:query', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1027, '字典新增', 105, 2, '#', '', '', 1, 0, 'F', '0', '0', 'system:dict:add', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1028, '字典修改', 105, 3, '#', '', '', 1, 0, 'F', '0', '0', 'system:dict:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1029, '字典删除', 105, 4, '#', '', '', 1, 0, 'F', '0', '0', 'system:dict:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1030, '字典导出', 105, 5, '#', '', '', 1, 0, 'F', '0', '0', 'system:dict:export', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1031, '参数查询', 106, 1, '#', '', '', 1, 0, 'F', '0', '0', 'system:config:query', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1032, '参数新增', 106, 2, '#', '', '', 1, 0, 'F', '0', '0', 'system:config:add', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1033, '参数修改', 106, 3, '#', '', '', 1, 0, 'F', '0', '0', 'system:config:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1034, '参数删除', 106, 4, '#', '', '', 1, 0, 'F', '0', '0', 'system:config:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1035, '参数导出', 106, 5, '#', '', '', 1, 0, 'F', '0', '0', 'system:config:export', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1036, '公告查询', 107, 1, '#', '', '', 1, 0, 'F', '0', '0', 'system:notice:query', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1037, '公告新增', 107, 2, '#', '', '', 1, 0, 'F', '0', '0', 'system:notice:add', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1038, '公告修改', 107, 3, '#', '', '', 1, 0, 'F', '0', '0', 'system:notice:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1039, '公告删除', 107, 4, '#', '', '', 1, 0, 'F', '0', '0', 'system:notice:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1041, '操作删除', 500, 2, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:operlog:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1042, '日志导出', 500, 4, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:operlog:export', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1044, '登录删除', 501, 2, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:logininfor:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1045, '日志导出', 501, 3, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:logininfor:export', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1048, '单条强退', 109, 3, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:online:forceLogout', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1050, '账户解锁', 501, 4, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:logininfor:unlock', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1055, '生成查询', 115, 1, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:query', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1056, '生成修改', 115, 2, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1057, '生成删除', 115, 3, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1058, '导入代码', 115, 2, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:import', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1059, '预览代码', 115, 4, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:preview', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1060, '生成代码', 115, 5, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:code', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1061, '客户端管理查询', 123, 1, '#', '', '', 1, 0, 'F', '0', '0', 'system:client:query', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1062, '客户端管理新增', 123, 2, '#', '', '', 1, 0, 'F', '0', '0', 'system:client:add', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1063, '客户端管理修改', 123, 3, '#', '', '', 1, 0, 'F', '0', '0', 'system:client:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1064, '客户端管理删除', 123, 4, '#', '', '', 1, 0, 'F', '0', '0', 'system:client:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1065, '客户端管理导出', 123, 5, '#', '', '', 1, 0, 'F', '0', '0', 'system:client:export', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1601, '文件上传', 118, 2, '#', '', '', 1, 0, 'F', '0', '0', 'system:oss:upload', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1602, '文件下载', 118, 3, '#', '', '', 1, 0, 'F', '0', '0', 'system:oss:download', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1603, '文件删除', 118, 4, '#', '', '', 1, 0, 'F', '0', '0', 'system:oss:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1620, '配置列表', 118, 5, '#', '', '', 1, 0, 'F', '0', '0', 'system:ossConfig:list', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1621, '配置添加', 118, 6, '#', '', '', 1, 0, 'F', '0', '0', 'system:ossConfig:add', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1622, '配置编辑', 118, 6, '#', '', '', 1, 0, 'F', '0', '0', 'system:ossConfig:edit', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (1623, '配置删除', 118, 6, '#', '', '', 1, 0, 'F', '0', '0', 'system:ossConfig:remove', '#', 100, 1, '2026-08-12 11:31:11', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096889215297806338, '流程管理', 0, 47, 'flow', null, null, 1, 0, 'M', '0', '0', null, 'swagger', 100, 1, '2026-09-07 17:12:02', 1, '2026-09-07 17:14:24', '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890549870813186, '流程定义', 2096889215297806338, 4, 'flowDefinition', 'biz/flow/flowDefinition/index', null, 1, 0, 'C', '0', '0', 'flow:flowDefinition:list', 'example', 100, 1, '2026-09-07 17:26:42', 1, '2026-09-08 14:06:20', '流程定义菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890549870813187, '流程定义查询', 2096890549870813186, 1, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowDefinition:query', '#', 100, 1, '2026-09-07 17:26:42', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890549870813188, '流程定义新增', 2096890549870813186, 2, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowDefinition:add', '#', 100, 1, '2026-09-07 17:26:42', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890549870813189, '流程定义修改', 2096890549870813186, 3, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowDefinition:edit', '#', 100, 1, '2026-09-07 17:26:42', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890549870813190, '流程定义删除', 2096890549870813186, 4, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowDefinition:remove', '#', 100, 1, '2026-09-07 17:26:42', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890549870813191, '流程定义导出', 2096890549870813186, 5, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowDefinition:export', '#', 100, 1, '2026-09-07 17:26:42', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890610780495874, '流程实例', 2096889215297806338, 5, 'flowInstance', 'biz/flow/flowInstance/index', null, 1, 0, 'C', '0', '0', 'flow:flowInstance:list', 'list', 100, 1, '2026-09-07 17:37:47', 1, '2026-09-08 14:06:13', '流程实例菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890610780495875, '流程实例查询', 2096890610780495874, 1, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowInstance:query', '#', 100, 1, '2026-09-07 17:37:47', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890610780495876, '流程实例新增', 2096890610780495874, 2, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowInstance:add', '#', 100, 1, '2026-09-07 17:37:47', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890610780495877, '流程实例修改', 2096890610780495874, 3, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowInstance:edit', '#', 100, 1, '2026-09-07 17:37:48', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890610780495878, '流程实例删除', 2096890610780495874, 4, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowInstance:remove', '#', 100, 1, '2026-09-07 17:37:48', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890610780495879, '流程实例导出', 2096890610780495874, 5, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowInstance:export', '#', 100, 1, '2026-09-07 17:37:48', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890626974703617, '流程节点查询', 2096890549870813186, 6, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowNode:list', '#', 100, 1, '2026-09-07 17:45:14', 1, '2026-10-24 10:00:00', '流程图节点列表（原「流程节点」页面权限）');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890626974703620, '流程节点修改', 2096890549870813186, 7, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowNode:edit', '#', 100, 1, '2026-09-07 17:45:14', 1, '2026-10-24 10:00:00', '流程图节点改名（原「流程节点」页按钮）');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890644997627906, '流程任务查询', 2096890610780495874, 6, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowTask:list', '#', 100, 1, '2026-09-07 17:49:56', 1, '2026-10-24 10:00:00', '查看链路 / 历史用（原「流程任务」页面权限）');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890650999676930, '流程历史查询', 2096890610780495874, 7, '#', '', null, 1, 0, 'F', '0', '0', 'flow:flowHistory:list', '#', 100, 1, '2026-09-07 17:55:41', 1, '2026-10-24 10:00:00', '查看历史抽屉用（原「流程历史」页面权限）');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890900000000001, '我的待办', 2096889215297806338, 1, 'flowTodo', 'biz/flow/flowTodo/index', null, 1, 0, 'C', '0', '0', null, 'form', 100, 1, '2026-09-07 20:56:51', 1, '2026-09-07 21:01:35', '我的待办');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890900000000002, '我的已办', 2096889215297806338, 2, 'flowDone', 'biz/flow/flowDone/index', null, 1, 0, 'C', '0', '0', null, 'finish', 100, 1, '2026-09-07 20:56:51', 1, '2026-09-07 21:01:47', '我的已办');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096890900000000003, '我的发起', 2096889215297806338, 3, 'flowInitiated', 'biz/flow/flowInitiated/index', null, 1, 0, 'C', '0', '0', null, 'edit', 100, 1, '2026-09-08 14:00:00', null, null, '我的发起');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2096891000000000001, '消息管理', 1, 13, 'message', 'system/message/index', null, 1, 0, 'C', '0', '0', 'system:message:list', 'message', 100, 1, '2026-09-08 20:22:09', 1, '2026-09-13 17:43:48', '消息通知目录');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2097301631324229635, '消息通知查询', 2096891000000000001, 1, '#', '', null, 1, 0, 'F', '0', '0', 'system:message:query', '#', 100, 1, '2026-09-08 20:33:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2097301631324229636, '消息通知新增', 2096891000000000001, 2, '#', '', null, 1, 0, 'F', '0', '0', 'system:message:add', '#', 100, 1, '2026-09-08 20:33:01', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2097301631324229637, '消息通知修改', 2096891000000000001, 3, '#', '', null, 1, 0, 'F', '0', '0', 'system:message:edit', '#', 100, 1, '2026-09-08 20:33:01', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2097301631324229638, '消息通知删除', 2096891000000000001, 4, '#', '', null, 1, 0, 'F', '0', '0', 'system:message:remove', '#', 100, 1, '2026-09-08 20:33:01', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2097301631324229639, '消息通知导出', 2096891000000000001, 5, '#', '', null, 1, 0, 'F', '0', '0', 'system:message:export', '#', 100, 1, '2026-09-08 20:33:01', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2098960100687142920, '常用功能', 1, 12, 'quickEntry', 'system/quickEntry/index', null, 1, 0, 'C', '0', '0', 'system:quickEntry:list', 'star', 100, 1, '2026-09-13 11:00:00', null, null, '首页快捷入口配置');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2098960100687142921, '常用功能查询', 2098960100687142920, 1, '#', '', null, 1, 0, 'F', '0', '0', 'system:quickEntry:query', '#', 100, 1, '2026-09-13 11:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2098960100687142922, '常用功能新增', 2098960100687142920, 2, '#', '', null, 1, 0, 'F', '0', '0', 'system:quickEntry:add', '#', 100, 1, '2026-09-13 11:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2098960100687142923, '常用功能修改', 2098960100687142920, 3, '#', '', null, 1, 0, 'F', '0', '0', 'system:quickEntry:edit', '#', 100, 1, '2026-09-13 11:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2098960100687142924, '常用功能删除', 2098960100687142920, 4, '#', '', null, 1, 0, 'F', '0', '0', 'system:quickEntry:remove', '#', 100, 1, '2026-09-13 11:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2100885775614517250, '消息通知', 0, 9, 'notification', 'system/notification/index', null, 1, 0, 'C', '0', '0', '', 'message', 100, 1, '2026-09-18 17:52:56', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2101592458552754177, '多级配置', 1, 14, 'configTree', 'system/configTree/index', null, 1, 0, 'C', '0', '0', 'system:configTree:list', 'tree', 100, 1, '2026-09-20 16:41:34', null, null, '多级配置菜单');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2101592458552754178, '多级配置查询', 2101592458552754177, 1, '#', '', null, 1, 0, 'F', '0', '0', 'system:configTree:query', '#', 100, 1, '2026-09-20 16:41:34', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2101592458552754179, '多级配置新增', 2101592458552754177, 2, '#', '', null, 1, 0, 'F', '0', '0', 'system:configTree:add', '#', 100, 1, '2026-09-20 16:41:34', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2101592458552754180, '多级配置修改', 2101592458552754177, 3, '#', '', null, 1, 0, 'F', '0', '0', 'system:configTree:edit', '#', 100, 1, '2026-09-20 16:41:34', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2101592458552754181, '多级配置删除', 2101592458552754177, 4, '#', '', null, 1, 0, 'F', '0', '0', 'system:configTree:remove', '#', 100, 1, '2026-09-20 16:41:34', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (2101592458552754182, '多级配置导出', 2101592458552754177, 5, '#', '', null, 1, 0, 'F', '0', '0', 'system:configTree:export', '#', 100, 1, '2026-09-20 16:41:34', null, null, '');

-- ----------------------------
-- AI 智能客服：顶级目录 + 3 个页面 + 8 个按钮权限
-- ----------------------------
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000001, 'AI 助手', 0, 52, 'ai', null, null, 1, 0, 'M', '0', '0', '', 'message', 100, 1, '2026-12-04 10:00:00', null, null, 'AI 智能客服');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000002, '智能对话', 920000000000000001, 1, 'chat', 'ai/chat/index', null, 1, 0, 'C', '0', '0', '', 'message', 100, 1, '2026-12-04 10:00:00', null, null, 'AI 多轮对话（SSE 流式）');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000003, 'AI 配置', 920000000000000001, 2, 'config', 'ai/config/index', null, 1, 0, 'C', '0', '0', 'ai:config:list', 'edit', 100, 1, '2026-12-04 10:00:00', null, null, '模型/密钥/提示词/召回参数维护');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000004, '知识库', 920000000000000001, 3, 'knowledge', 'ai/knowledge/index', null, 1, 0, 'C', '0', '0', 'ai:knowledge:list', 'documentation', 100, 1, '2026-12-04 10:00:00', null, null, '智能客服知识文档与切片');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000005, 'AI配置查询', 920000000000000003, 1, '#', '', null, 1, 0, 'F', '0', '0', 'ai:config:query', '#', 100, 1, '2026-12-04 10:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000006, 'AI配置新增', 920000000000000003, 2, '#', '', null, 1, 0, 'F', '0', '0', 'ai:config:add', '#', 100, 1, '2026-12-04 10:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000007, 'AI配置修改', 920000000000000003, 3, '#', '', null, 1, 0, 'F', '0', '0', 'ai:config:edit', '#', 100, 1, '2026-12-04 10:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000008, 'AI配置删除', 920000000000000003, 4, '#', '', null, 1, 0, 'F', '0', '0', 'ai:config:remove', '#', 100, 1, '2026-12-04 10:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000009, '知识库查询', 920000000000000004, 1, '#', '', null, 1, 0, 'F', '0', '0', 'ai:knowledge:query', '#', 100, 1, '2026-12-04 10:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000010, '知识库新增', 920000000000000004, 2, '#', '', null, 1, 0, 'F', '0', '0', 'ai:knowledge:add', '#', 100, 1, '2026-12-04 10:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000011, '知识库修改', 920000000000000004, 3, '#', '', null, 1, 0, 'F', '0', '0', 'ai:knowledge:edit', '#', 100, 1, '2026-12-04 10:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) values (920000000000000012, '知识库删除', 920000000000000004, 4, '#', '', null, 1, 0, 'F', '0', '0', 'ai:knowledge:remove', '#', 100, 1, '2026-12-04 10:00:00', null, null, '');

-- ----------------------------
-- 7、用户和角色关联表
-- ----------------------------
CREATE TABLE `sys_user_role` (
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  PRIMARY KEY (`user_id`,`role_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='用户和角色关联表';

-- ----------------------------
-- 初始化-用户和角色关联表数据
-- ----------------------------
insert into sys_user_role (user_id, role_id) values (1, 1);

-- ----------------------------
-- 8、角色和菜单关联表
-- ----------------------------
CREATE TABLE `sys_role_menu` (
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `menu_id` bigint NOT NULL COMMENT '菜单ID',
  PRIMARY KEY (`role_id`,`menu_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='角色和菜单关联表';

-- ----------------------------
-- 9、角色和部门关联表
-- ----------------------------
CREATE TABLE `sys_role_dept` (
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `dept_id` bigint NOT NULL COMMENT '部门ID',
  PRIMARY KEY (`role_id`,`dept_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='角色和部门关联表';

-- ----------------------------
-- 10、用户与岗位关联表
-- ----------------------------
CREATE TABLE `sys_user_post` (
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `post_id` bigint NOT NULL COMMENT '岗位ID',
  PRIMARY KEY (`user_id`,`post_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='用户与岗位关联表';

-- ----------------------------
-- 初始化-用户与岗位关联表数据
-- ----------------------------
insert into sys_user_post (user_id, post_id) values (1, 1);

-- ----------------------------
-- 11、操作日志记录
-- ----------------------------
CREATE TABLE `sys_oper_log` (
  `oper_id` bigint NOT NULL COMMENT '日志主键',
  `title` varchar(50) DEFAULT '' COMMENT '模块标题',
  `business_type` int DEFAULT '0' COMMENT '业务类型（0其它 1新增 2修改 3删除）',
  `method` varchar(100) DEFAULT '' COMMENT '方法名称',
  `request_method` varchar(10) DEFAULT '' COMMENT '请求方式',
  `operator_type` int DEFAULT '0' COMMENT '操作类别（0其它 1后台用户 2手机端用户）',
  `oper_name` varchar(50) DEFAULT '' COMMENT '操作人员',
  `dept_name` varchar(50) DEFAULT '' COMMENT '部门名称',
  `oper_url` varchar(255) DEFAULT '' COMMENT '请求URL',
  `oper_ip` varchar(128) DEFAULT '' COMMENT '主机地址',
  `oper_location` varchar(255) DEFAULT '' COMMENT '操作地点',
  `oper_param` varchar(4000) DEFAULT '' COMMENT '请求参数',
  `json_result` varchar(4000) DEFAULT '' COMMENT '返回参数',
  `status` int DEFAULT '0' COMMENT '操作状态（0正常 1异常）',
  `error_msg` varchar(4000) DEFAULT '' COMMENT '错误消息',
  `oper_time` datetime DEFAULT NULL COMMENT '操作时间',
  `cost_time` bigint DEFAULT '0' COMMENT '消耗时间',
  PRIMARY KEY (`oper_id`) USING BTREE,
  KEY `idx_sys_oper_log_bt` (`business_type`) USING BTREE,
  KEY `idx_sys_oper_log_s` (`status`) USING BTREE,
  KEY `idx_sys_oper_log_ot` (`oper_time`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='操作日志记录';

-- ----------------------------
-- 12、字典类型表
-- ----------------------------
CREATE TABLE `sys_dict_type` (
  `dict_id` bigint NOT NULL COMMENT '字典主键',
  `dict_name` varchar(100) DEFAULT '' COMMENT '字典名称',
  `dict_type` varchar(100) DEFAULT '' COMMENT '字典类型',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`dict_id`) USING BTREE,
  UNIQUE KEY `dict_type` (`dict_type`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='字典类型表';

-- ----------------------------
-- 初始化-字典类型表数据
-- ----------------------------
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (1, '用户性别', 'sys_user_sex', 100, 1, '2026-08-12 11:31:14', null, null, '用户性别列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (2, '菜单状态', 'sys_show_hide', 100, 1, '2026-08-12 11:31:14', null, null, '菜单状态列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (3, '系统开关', 'sys_normal_disable', 100, 1, '2026-08-12 11:31:14', null, null, '系统开关列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (6, '系统是否', 'sys_yes_no', 100, 1, '2026-08-12 11:31:14', null, null, '系统是否列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (7, '通知类型', 'sys_notice_type', 100, 1, '2026-08-12 11:31:14', null, null, '通知类型列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (8, '通知状态', 'sys_notice_status', 100, 1, '2026-08-12 11:31:14', null, null, '通知状态列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (9, '操作类型', 'sys_oper_type', 100, 1, '2026-08-12 11:31:14', null, null, '操作类型列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (10, '系统状态', 'sys_common_status', 100, 1, '2026-08-12 11:31:14', null, null, '登录状态列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (11, '授权类型', 'sys_grant_type', 100, 1, '2026-08-12 11:31:14', null, null, '认证授权类型');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (12, '设备类型', 'sys_device_type', 100, 1, '2026-08-12 11:31:14', null, null, '客户端设备类型');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (13, '用户类型', 'sys_user_type', 100, 1, '2026-09-05 15:52:54', null, null, '用户类型列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (16, '流程节点类型', 'biz_flow_node_type', 100, 1, '2026-09-07 20:06:13', null, null, '流程节点类型列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (17, '审批人类型', 'biz_flow_approver_type', 100, 1, '2026-09-07 20:06:14', null, null, '审批人类型列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (18, '审批方式', 'biz_flow_approve_mode', 100, 1, '2026-09-07 20:06:14', null, null, '审批方式列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (19, '流程状态', 'biz_flow_status', 100, 1, '2026-09-07 20:06:14', null, null, '流程定义状态列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (20, '流程实例状态', 'biz_flow_instance_status', 100, 1, '2026-09-07 20:06:14', null, null, '流程实例状态列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (21, '流程任务状态', 'biz_flow_task_status', 100, 1, '2026-09-07 20:06:14', null, null, '流程任务状态列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (22, '拓展字段类型', 'biz_flow_ext_field_type', 100, 1, '2026-09-07 20:06:14', null, null, '拓展字段类型列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (23, '历史操作类型', 'biz_flow_history_action', 100, 1, '2026-09-07 20:06:14', null, null, '历史操作类型列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (24, '流程业务类型', 'biz_flow_business_type', 100, 1, '2026-09-08 15:30:28', null, null, '流程业务类型列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (25, '消息类型', 'sys_message_type', 100, 1, '2026-09-08 20:22:08', null, null, '消息类型列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (26, '业务类型', 'biz_business_type', 100, 1, '2026-09-08 20:22:08', null, null, '业务类型列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (27, '消息已读状态', 'sys_message_read_flag', 100, 1, '2026-09-08 21:17:01', null, null, '消息已读状态列表');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values (29, '常用功能跳转类型', 'sys_quick_entry_link_type', 100, 1, '2026-09-13 11:00:00', null, null, '常用功能跳转类型列表');

-- ----------------------------
-- 13、字典数据表
-- ----------------------------
CREATE TABLE `sys_dict_data` (
  `dict_code` bigint NOT NULL COMMENT '字典编码',
  `dict_sort` int DEFAULT '0' COMMENT '字典排序',
  `dict_label` varchar(100) DEFAULT '' COMMENT '字典标签',
  `dict_value` varchar(100) DEFAULT '' COMMENT '字典键值',
  `dict_type` varchar(100) DEFAULT '' COMMENT '字典类型',
  `css_class` varchar(100) DEFAULT NULL COMMENT '样式属性（其他样式扩展）',
  `list_class` varchar(100) DEFAULT NULL COMMENT '表格回显样式',
  `is_default` char(1) DEFAULT 'N' COMMENT '是否默认（Y是 N否）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`dict_code`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='字典数据表';

-- ----------------------------
-- 初始化-字典数据表数据
-- ----------------------------
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (1, 1, '男', '0', 'sys_user_sex', '', '', 'Y', 100, 1, '2026-08-12 11:31:14', null, null, '性别男');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (2, 2, '女', '1', 'sys_user_sex', '', '', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '性别女');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (3, 3, '未知', '2', 'sys_user_sex', '', '', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '性别未知');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (4, 1, '显示', '0', 'sys_show_hide', '', 'primary', 'Y', 100, 1, '2026-08-12 11:31:14', null, null, '显示菜单');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (5, 2, '隐藏', '1', 'sys_show_hide', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '隐藏菜单');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (6, 1, '正常', '0', 'sys_normal_disable', '', 'primary', 'Y', 100, 1, '2026-08-12 11:31:14', null, null, '正常状态');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (7, 2, '停用', '1', 'sys_normal_disable', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '停用状态');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (12, 1, '是', 'Y', 'sys_yes_no', '', 'primary', 'Y', 100, 1, '2026-08-12 11:31:14', null, null, '系统默认是');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (13, 2, '否', 'N', 'sys_yes_no', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '系统默认否');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (14, 1, '通知', '1', 'sys_notice_type', '', 'warning', 'Y', 100, 1, '2026-08-12 11:31:14', null, null, '通知');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (15, 2, '公告', '2', 'sys_notice_type', '', 'success', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '公告');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (16, 1, '正常', '0', 'sys_notice_status', '', 'primary', 'Y', 100, 1, '2026-08-12 11:31:14', null, null, '正常状态');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (17, 2, '关闭', '1', 'sys_notice_status', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '关闭状态');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (18, 1, '新增', '1', 'sys_oper_type', '', 'info', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '新增操作');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (19, 2, '修改', '2', 'sys_oper_type', '', 'info', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '修改操作');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (20, 3, '删除', '3', 'sys_oper_type', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '删除操作');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (21, 4, '授权', '4', 'sys_oper_type', '', 'primary', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '授权操作');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (22, 5, '导出', '5', 'sys_oper_type', '', 'warning', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '导出操作');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (23, 6, '导入', '6', 'sys_oper_type', '', 'warning', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '导入操作');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (24, 7, '强退', '7', 'sys_oper_type', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '强退操作');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (25, 8, '生成代码', '8', 'sys_oper_type', '', 'warning', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '生成操作');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (26, 9, '清空数据', '9', 'sys_oper_type', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '清空操作');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (27, 1, '成功', '0', 'sys_common_status', '', 'primary', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '正常状态');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (28, 2, '失败', '1', 'sys_common_status', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '停用状态');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (29, 99, '其他', '0', 'sys_oper_type', '', 'info', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '其他操作');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (30, 0, '密码认证', 'password', 'sys_grant_type', 'el-check-tag', 'default', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '密码认证');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (31, 0, '短信认证', 'sms', 'sys_grant_type', 'el-check-tag', 'default', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '短信认证');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (32, 0, '邮件认证', 'email', 'sys_grant_type', 'el-check-tag', 'default', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '邮件认证');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (33, 0, '小程序认证', 'xcx', 'sys_grant_type', 'el-check-tag', 'default', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '小程序认证');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (34, 0, '三方登录认证', 'social', 'sys_grant_type', 'el-check-tag', 'default', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '三方登录认证');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (35, 0, 'PC', 'pc', 'sys_device_type', '', 'default', 'N', 100, 1, '2026-08-12 11:31:14', null, null, 'PC');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (36, 0, '安卓', 'android', 'sys_device_type', '', 'default', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '安卓');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (37, 0, 'iOS', 'ios', 'sys_device_type', '', 'default', 'N', 100, 1, '2026-08-12 11:31:14', null, null, 'iOS');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (38, 0, '小程序', 'xcx', 'sys_device_type', '', 'default', 'N', 100, 1, '2026-08-12 11:31:14', null, null, '小程序');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (39, 0, '本企业用户', 'sys_user', 'sys_user_type', '', 'primary', 'Y', 100, 1, '2026-09-05 15:52:58', null, null, '本企业用户');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (40, 1, '散户', 'app_user', 'sys_user_type', '', 'default', 'N', 100, 1, '2026-09-05 15:52:42', null, null, '散户');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (46, 0, '开始', '0', 'biz_flow_node_type', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:26', null, null, '开始节点');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (47, 1, '审批', '1', 'biz_flow_node_type', '', 'success', 'N', 100, 1, '2026-09-07 20:09:26', null, null, '审批节点');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (48, 2, '结束', '2', 'biz_flow_node_type', '', 'info', 'N', 100, 1, '2026-09-07 20:09:26', null, null, '结束节点');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (49, 0, '指定成员', 'user', 'biz_flow_approver_type', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:26', null, null, '指定成员');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (50, 1, '指定角色', 'role', 'biz_flow_approver_type', '', 'success', 'N', 100, 1, '2026-09-07 20:09:26', null, null, '指定角色');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (51, 2, '表达式', 'expr', 'biz_flow_approver_type', '', 'warning', 'N', 100, 1, '2026-09-07 20:09:26', null, null, '表达式');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (52, 0, '单人', 'single', 'biz_flow_approve_mode', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:26', null, null, '单人');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (53, 1, '会签', 'all', 'biz_flow_approve_mode', '', 'success', 'N', 100, 1, '2026-09-07 20:09:26', null, null, '会签');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (54, 2, '或签', 'any', 'biz_flow_approve_mode', '', 'warning', 'N', 100, 1, '2026-09-07 20:09:26', null, null, '或签');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (55, 0, '启用', '0', 'biz_flow_status', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:26', null, null, '启用');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (56, 1, '停用', '1', 'biz_flow_status', '', 'danger', 'N', 100, 1, '2026-09-07 20:09:26', null, null, '停用');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (57, 0, '进行中', '0', 'biz_flow_instance_status', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:27', null, null, '进行中');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (58, 1, '已通过', '1', 'biz_flow_instance_status', '', 'success', 'N', 100, 1, '2026-09-07 20:09:27', null, null, '已通过');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (59, 2, '已驳回', '2', 'biz_flow_instance_status', '', 'danger', 'N', 100, 1, '2026-09-07 20:09:27', null, null, '已驳回');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (60, 3, '已撤销', '3', 'biz_flow_instance_status', '', 'info', 'N', 100, 1, '2026-09-07 20:09:27', null, null, '已撤销');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (61, 0, '待办', '0', 'biz_flow_task_status', '', 'warning', 'Y', 100, 1, '2026-09-07 20:09:27', null, null, '待办');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (62, 1, '已通过', '1', 'biz_flow_task_status', '', 'success', 'N', 100, 1, '2026-09-07 20:09:27', null, null, '已通过');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (63, 2, '已驳回', '2', 'biz_flow_task_status', '', 'danger', 'N', 100, 1, '2026-09-07 20:09:27', null, null, '已驳回');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (64, 3, '已转办', '3', 'biz_flow_task_status', '', 'info', 'N', 100, 1, '2026-09-07 20:09:27', null, null, '已转办');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (65, 4, '已撤销', '4', 'biz_flow_task_status', '', 'info', 'N', 100, 1, '2026-09-07 20:09:27', null, null, '已撤销');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (66, 5, '未到达', '5', 'biz_flow_task_status', '', 'info', 'N', 100, 1, '2026-09-07 20:09:27', null, null, '未到达');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (67, 6, '已跳过', '6', 'biz_flow_task_status', '', 'info', 'N', 100, 1, '2026-09-07 20:09:27', null, null, '已跳过');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (68, 0, '文本', 'text', 'biz_flow_ext_field_type', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:27', null, null, '文本');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (69, 1, '图片', 'image', 'biz_flow_ext_field_type', '', 'success', 'N', 100, 1, '2026-09-07 20:09:27', null, null, '图片');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (70, 2, '附件', 'file', 'biz_flow_ext_field_type', '', 'warning', 'N', 100, 1, '2026-09-07 20:09:28', null, null, '附件');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (71, 3, 'JSON对象', 'json', 'biz_flow_ext_field_type', '', 'info', 'N', 100, 1, '2026-09-07 20:09:28', null, null, 'JSON对象');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (72, 0, '发起', 'submit', 'biz_flow_history_action', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:28', null, null, '发起');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (73, 1, '通过', 'approve', 'biz_flow_history_action', '', 'success', 'N', 100, 1, '2026-09-07 20:09:28', null, null, '通过');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (74, 2, '驳回', 'reject', 'biz_flow_history_action', '', 'danger', 'N', 100, 1, '2026-09-07 20:09:28', null, null, '驳回');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (75, 3, '转办', 'transfer', 'biz_flow_history_action', '', 'warning', 'N', 100, 1, '2026-09-07 20:09:28', null, null, '转办');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (76, 4, '撤销', 'cancel', 'biz_flow_history_action', '', 'info', 'N', 100, 1, '2026-09-07 20:09:28', null, null, '撤销');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (77, 5, '重新提交', 'resubmit', 'biz_flow_history_action', '', 'primary', 'N', 100, 1, '2026-09-08 14:01:08', null, null, '重新提交');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (80, 0, '业务', '1', 'sys_message_type', '', 'primary', 'Y', 100, 1, '2026-09-08 20:22:08', null, null, '业务消息');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (81, 1, '流程', '2', 'sys_message_type', '', 'success', 'N', 100, 1, '2026-09-08 20:22:08', null, null, '流程消息');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (84, 0, '未读', '0', 'sys_message_read_flag', '', 'warning', 'Y', 100, 1, '2026-09-08 21:17:01', null, null, '未读');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (85, 1, '已读', '1', 'sys_message_read_flag', '', 'success', 'N', 100, 1, '2026-09-08 21:17:01', null, null, '已读');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (88, 1, '站内路由', '0', 'sys_quick_entry_link_type', '', 'primary', 'Y', 100, 1, '2026-09-13 11:00:00', null, null, '站内路由');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (89, 2, '外链', '1', 'sys_quick_entry_link_type', '', 'warning', 'N', 100, 1, '2026-09-13 11:00:00', null, null, '外链地址');

-- ----------------------------
-- 14、参数配置表
-- ----------------------------
CREATE TABLE `sys_config` (
  `config_id` bigint NOT NULL COMMENT '参数主键',
  `config_name` varchar(100) DEFAULT '' COMMENT '参数名称',
  `config_key` varchar(100) DEFAULT '' COMMENT '参数键名',
  `config_value` varchar(500) DEFAULT '' COMMENT '参数键值',
  `config_type` char(1) DEFAULT 'N' COMMENT '系统内置（Y是 N否）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`config_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='参数配置表';

-- ----------------------------
-- 初始化-参数配置表数据
-- ----------------------------
insert into sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) values (1, '主框架页-默认皮肤样式名称', 'sys.index.skinName', 'skin-blue', 'Y', 100, 1, '2026-08-12 11:31:14', null, null, '蓝色 skin-blue、绿色 skin-green、紫色 skin-purple、红色 skin-red、黄色 skin-yellow');
insert into sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) values (2, '用户管理-账号初始密码', 'sys.user.initPassword', '123456', 'Y', 100, 1, '2026-08-12 11:31:14', null, null, '初始化密码 123456');
insert into sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) values (3, '主框架页-侧边栏主题', 'sys.index.sideTheme', 'theme-dark', 'Y', 100, 1, '2026-08-12 11:31:14', 1, '2026-08-12 14:22:22', '深色主题theme-dark，浅色主题theme-light');
insert into sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) values (5, '账号自助-是否开启用户注册功能', 'sys.account.registerUser', 'false', 'Y', 100, 1, '2026-08-12 11:31:14', null, null, '是否开启注册用户功能（true开启，false关闭）');
insert into sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) values (11, 'OSS预览列表资源开关', 'sys.oss.previewListResource', 'true', 'Y', 100, 1, '2026-08-12 11:31:14', null, null, 'true:开启, false:关闭');
insert into sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) values (12, '移动端版本策略', 'app.version', '{"android":{"minCode":0,"versionName":"1.0.0","url":""},"ios":{"minCode":0,"versionName":"1.0.0","url":""},"h5":{"minCode":0}}', 'N', 100, 1, '2026-11-17 10:00:00', null, null, '低于 minCode 的客户端强制更新；minCode=0 表示该平台不强制');
insert into sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) values (13, '用户管理-初始密码强制修改开关', 'sys.user.forceChangeInitPwd', 'true', 'Y', 100, 1, '2026-11-27 10:00:00', null, null, 'true：登录密码为初始密码时强制先修改；false：不强制（参数设置页可改）');
insert into sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) values (14, 'AI助手-功能开关', 'ai.enabled', 'false', 'Y', 100, 1, '2026-12-04 10:00:00', null, null, 'true 开启，false 关闭；模型/密钥等参数在「AI 配置」菜单维护');

-- ----------------------------
-- 15、系统访问记录
-- ----------------------------
CREATE TABLE `sys_logininfor` (
  `info_id` bigint NOT NULL COMMENT '访问ID',
  `user_name` varchar(50) DEFAULT '' COMMENT '用户账号',
  `client_key` varchar(32) DEFAULT '' COMMENT '客户端',
  `device_type` varchar(32) DEFAULT '' COMMENT '设备类型',
  `ipaddr` varchar(128) DEFAULT '' COMMENT '登录IP地址',
  `login_location` varchar(255) DEFAULT '' COMMENT '登录地点',
  `browser` varchar(50) DEFAULT '' COMMENT '浏览器类型',
  `os` varchar(50) DEFAULT '' COMMENT '操作系统',
  `status` char(1) DEFAULT '0' COMMENT '登录状态（0成功 1失败）',
  `msg` varchar(255) DEFAULT '' COMMENT '提示消息',
  `login_time` datetime DEFAULT NULL COMMENT '访问时间',
  PRIMARY KEY (`info_id`) USING BTREE,
  KEY `idx_sys_logininfor_s` (`status`) USING BTREE,
  KEY `idx_sys_logininfor_lt` (`login_time`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='系统访问记录';

-- ----------------------------
-- 16、通知公告表
-- ----------------------------
CREATE TABLE `sys_notice` (
  `notice_id` bigint NOT NULL COMMENT '公告ID',
  `notice_title` varchar(50) NOT NULL COMMENT '公告标题',
  `notice_type` char(1) NOT NULL COMMENT '公告类型（1通知 2公告）',
  `notice_content` longblob COMMENT '公告内容',
  `status` char(1) DEFAULT '0' COMMENT '公告状态（0正常 1关闭）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`notice_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='通知公告表';

-- ----------------------------
-- 17、代码生成业务表
-- ----------------------------
CREATE TABLE `gen_table` (
  `table_id` bigint NOT NULL COMMENT '编号',
  `data_name` varchar(200) DEFAULT '' COMMENT '数据源名称',
  `table_name` varchar(200) DEFAULT '' COMMENT '表名称',
  `table_comment` varchar(500) DEFAULT '' COMMENT '表描述',
  `sub_table_name` varchar(64) DEFAULT NULL COMMENT '关联子表的表名',
  `sub_table_fk_name` varchar(64) DEFAULT NULL COMMENT '子表关联的外键名',
  `class_name` varchar(100) DEFAULT '' COMMENT '实体类名称',
  `tpl_category` varchar(200) DEFAULT 'crud' COMMENT '使用的模板（crud单表操作 tree树表操作）',
  `package_name` varchar(100) DEFAULT NULL COMMENT '生成包路径',
  `module_name` varchar(30) DEFAULT NULL COMMENT '生成模块名',
  `business_name` varchar(30) DEFAULT NULL COMMENT '生成业务名',
  `function_name` varchar(50) DEFAULT NULL COMMENT '生成功能名',
  `function_author` varchar(50) DEFAULT NULL COMMENT '生成功能作者',
  `gen_type` char(1) DEFAULT '0' COMMENT '生成代码方式（0zip压缩包 1自定义路径）',
  `gen_path` varchar(200) DEFAULT '/' COMMENT '生成路径（不填默认项目路径）',
  `options` varchar(1000) DEFAULT NULL COMMENT '其它生成选项',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`table_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='代码生成业务表';

-- ----------------------------
-- 18、代码生成业务表字段
-- ----------------------------
CREATE TABLE `gen_table_column` (
  `column_id` bigint NOT NULL COMMENT '编号',
  `table_id` bigint DEFAULT NULL COMMENT '归属表编号',
  `column_name` varchar(200) DEFAULT NULL COMMENT '列名称',
  `column_comment` varchar(500) DEFAULT NULL COMMENT '列描述',
  `column_type` varchar(100) DEFAULT NULL COMMENT '列类型',
  `java_type` varchar(500) DEFAULT NULL COMMENT 'JAVA类型',
  `java_field` varchar(200) DEFAULT NULL COMMENT 'JAVA字段名',
  `is_pk` char(1) DEFAULT NULL COMMENT '是否主键（1是）',
  `is_increment` char(1) DEFAULT NULL COMMENT '是否自增（1是）',
  `is_required` char(1) DEFAULT NULL COMMENT '是否必填（1是）',
  `is_insert` char(1) DEFAULT NULL COMMENT '是否为插入字段（1是）',
  `is_edit` char(1) DEFAULT NULL COMMENT '是否编辑字段（1是）',
  `is_list` char(1) DEFAULT NULL COMMENT '是否列表字段（1是）',
  `is_query` char(1) DEFAULT NULL COMMENT '是否查询字段（1是）',
  `query_type` varchar(200) DEFAULT 'EQ' COMMENT '查询方式（等于、不等于、大于、小于、范围）',
  `html_type` varchar(200) DEFAULT NULL COMMENT '显示类型（文本框、文本域、下拉框、复选框、单选框、日期控件）',
  `dict_type` varchar(200) DEFAULT '' COMMENT '字典类型',
  `sort` int DEFAULT NULL COMMENT '排序',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`column_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='代码生成业务表字段';

-- ----------------------------
-- 19、OSS对象存储表
-- ----------------------------
CREATE TABLE `sys_oss` (
  `oss_id` bigint NOT NULL COMMENT '对象存储主键',
  `file_name` varchar(255) NOT NULL DEFAULT '' COMMENT '文件名',
  `original_name` varchar(255) NOT NULL DEFAULT '' COMMENT '原名',
  `file_suffix` varchar(10) NOT NULL DEFAULT '' COMMENT '文件后缀名',
  `url` varchar(500) NOT NULL COMMENT 'URL地址',
  `ext1` text COMMENT '扩展字段',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `create_by` bigint DEFAULT NULL COMMENT '上传人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人',
  `service` varchar(20) NOT NULL DEFAULT 'minio' COMMENT '服务商',
  PRIMARY KEY (`oss_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='OSS对象存储表';

-- ----------------------------
-- 20、对象存储配置表
-- ----------------------------
CREATE TABLE `sys_oss_config` (
  `oss_config_id` bigint NOT NULL COMMENT '主键',
  `config_key` varchar(20) NOT NULL DEFAULT '' COMMENT '配置key',
  `access_key` varchar(255) DEFAULT '' COMMENT 'accessKey',
  `secret_key` varchar(255) DEFAULT '' COMMENT '秘钥',
  `bucket_name` varchar(255) DEFAULT '' COMMENT '桶名称',
  `prefix` varchar(255) DEFAULT '' COMMENT '前缀',
  `endpoint` varchar(255) DEFAULT '' COMMENT '访问站点',
  `domain` varchar(255) DEFAULT '' COMMENT '自定义域名',
  `is_https` char(1) DEFAULT 'N' COMMENT '是否https（Y=是,N=否）',
  `region` varchar(255) DEFAULT '' COMMENT '域',
  `access_policy` char(1) NOT NULL DEFAULT '1' COMMENT '桶权限类型(0=private 1=public 2=custom)',
  `status` char(1) DEFAULT '1' COMMENT '是否默认（0=是,1=否）',
  `ext1` varchar(255) DEFAULT '' COMMENT '扩展字段',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`oss_config_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='对象存储配置表';

-- ----------------------------
-- 初始化-对象存储配置表数据
-- ----------------------------
insert into sys_oss_config (oss_config_id, config_key, access_key, secret_key, bucket_name, prefix, endpoint, domain, is_https, region, access_policy, status, ext1, create_dept, create_by, create_time, update_by, update_time, remark) values (1, 'minio', 'yuex', 'yuex123', 'yuex', '', '127.0.0.1:9000', '', 'N', '', '1', '0', '', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17', null);
insert into sys_oss_config (oss_config_id, config_key, access_key, secret_key, bucket_name, prefix, endpoint, domain, is_https, region, access_policy, status, ext1, create_dept, create_by, create_time, update_by, update_time, remark) values (2, 'qiniu', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'yuex', '', 's3-cn-north-1.qiniucs.com', '', 'N', '', '1', '1', '', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17', null);
insert into sys_oss_config (oss_config_id, config_key, access_key, secret_key, bucket_name, prefix, endpoint, domain, is_https, region, access_policy, status, ext1, create_dept, create_by, create_time, update_by, update_time, remark) values (3, 'aliyun', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'yuex', '', 'oss-cn-beijing.aliyuncs.com', '', 'N', '', '1', '1', '', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17', null);
insert into sys_oss_config (oss_config_id, config_key, access_key, secret_key, bucket_name, prefix, endpoint, domain, is_https, region, access_policy, status, ext1, create_dept, create_by, create_time, update_by, update_time, remark) values (4, 'qcloud', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'yuex-1240000000', '', 'cos.ap-beijing.myqcloud.com', '', 'N', 'ap-beijing', '1', '1', '', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17', null);
insert into sys_oss_config (oss_config_id, config_key, access_key, secret_key, bucket_name, prefix, endpoint, domain, is_https, region, access_policy, status, ext1, create_dept, create_by, create_time, update_by, update_time, remark) values (5, 'image', 'yuex', 'yuex123', 'yuex', 'image', '127.0.0.1:9000', '', 'N', '', '1', '1', '', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17', null);

-- ----------------------------
-- 21、系统授权表
-- ----------------------------
CREATE TABLE `sys_client` (
  `id` bigint NOT NULL COMMENT 'id',
  `client_id` varchar(64) DEFAULT NULL COMMENT '客户端id',
  `client_key` varchar(32) DEFAULT NULL COMMENT '客户端key',
  `client_secret` varchar(255) DEFAULT NULL COMMENT '客户端秘钥',
  `grant_type` varchar(255) DEFAULT NULL COMMENT '授权类型',
  `device_type` varchar(32) DEFAULT NULL COMMENT '设备类型',
  `active_timeout` int DEFAULT '1800' COMMENT 'token活跃超时时间',
  `timeout` int DEFAULT '604800' COMMENT 'token固定超时',
  `status` char(1) DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='系统授权表';

-- ----------------------------
-- 初始化-系统授权表数据
-- ----------------------------
insert into sys_client (id, client_id, client_key, client_secret, grant_type, device_type, active_timeout, timeout, status, del_flag, create_dept, create_by, create_time, update_by, update_time) values (1, 'e5cd7e4891bf95d1d19206ce24a7b32e', 'pc', 'pc123', 'password,social', 'pc', 1800, 604800, '0', '0', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17');
insert into sys_client (id, client_id, client_key, client_secret, grant_type, device_type, active_timeout, timeout, status, del_flag, create_dept, create_by, create_time, update_by, update_time) values (2, '428a8310cd442757ae699df5d894f051', 'app', 'app123', 'password,sms,social', 'android', 1800, 604800, '0', '0', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17');

-- ----------------------------
-- 22、测试单表
-- ----------------------------
CREATE TABLE `test_demo` (
  `id` bigint NOT NULL COMMENT '主键',
  `dept_id` bigint DEFAULT NULL COMMENT '部门id',
  `user_id` bigint DEFAULT NULL COMMENT '用户id',
  `order_num` int DEFAULT '0' COMMENT '排序号',
  `test_key` varchar(255) DEFAULT NULL COMMENT 'key键',
  `value` varchar(255) DEFAULT NULL COMMENT '值',
  `version` int DEFAULT '0' COMMENT '版本',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `create_by` bigint DEFAULT NULL COMMENT '创建人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人',
  `del_flag` int DEFAULT '0' COMMENT '删除标志',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='测试单表';

-- ----------------------------
-- 23、测试树表
-- ----------------------------
CREATE TABLE `test_tree` (
  `id` bigint NOT NULL COMMENT '主键',
  `parent_id` bigint DEFAULT '0' COMMENT '父id',
  `dept_id` bigint DEFAULT NULL COMMENT '部门id',
  `user_id` bigint DEFAULT NULL COMMENT '用户id',
  `tree_name` varchar(255) DEFAULT NULL COMMENT '值',
  `version` int DEFAULT '0' COMMENT '版本',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `create_by` bigint DEFAULT NULL COMMENT '创建人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新人',
  `del_flag` int DEFAULT '0' COMMENT '删除标志',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='测试树表';

-- ----------------------------
-- 业务流程 / 消息模块
-- ----------------------------

-- ----------------------------
-- 24、流程定义表
-- ----------------------------
CREATE TABLE `biz_flow_definition` (
  `definition_id` bigint NOT NULL COMMENT '流程定义ID',
  `flow_name` varchar(100) NOT NULL COMMENT '流程名称',
  `flow_key` varchar(100) NOT NULL COMMENT '流程标识（业务引用，如 leave/expense）',
  `status` char(1) DEFAULT '0' COMMENT '状态（0启用 1停用）',
  `version` int DEFAULT '1' COMMENT '版本号',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`definition_id`) USING BTREE,
  KEY `idx_flow_key` (`flow_key`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='流程定义表';

-- ----------------------------
-- 25、流程节点表
-- ----------------------------
CREATE TABLE `biz_flow_node` (
  `node_id` bigint NOT NULL COMMENT '节点ID',
  `definition_id` bigint NOT NULL COMMENT '流程定义ID',
  `node_name` varchar(100) NOT NULL COMMENT '节点名称',
  `node_type` char(1) NOT NULL COMMENT '节点类型（0开始 1审批 2结束）',
  `node_sort` int DEFAULT '0' COMMENT '节点排序（决定流转顺序）',
  `approver_type` varchar(20) DEFAULT '' COMMENT '审批人类型（user指定成员 role指定角色 expr表达式）',
  `approver_config` varchar(1000) DEFAULT '' COMMENT '审批人配置（user/role存ID集合JSON，expr存#类名.方法名(参数)表达式）',
  `approve_mode` varchar(20) DEFAULT 'single' COMMENT '审批方式（single单人 all会签 any或签）',
  `pick_assignee` char(1) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '0' COMMENT '是否由上一审批人指定审批人（0否 1是；为 1 时审批人配置作为候选范围）',
  `condition_expr` varchar(500) DEFAULT '' COMMENT '条件表达式（支持${}与SpringEL，发起及审批后按条件动态重建链路，不满足的节点删除，为空表示总是参与）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`node_id`) USING BTREE,
  KEY `idx_definition` (`definition_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='流程节点表';

-- ----------------------------
-- 26、流程实例表
-- ----------------------------
CREATE TABLE `biz_flow_instance` (
  `instance_id` bigint NOT NULL COMMENT '流程实例ID',
  `definition_id` bigint NOT NULL COMMENT '流程定义ID',
  `business_type` varchar(50) DEFAULT '' COMMENT '业务类型',
  `business_id` varchar(64) DEFAULT '' COMMENT '业务主键ID',
  `title` varchar(200) DEFAULT '' COMMENT '流程标题',
  `initiator_id` bigint NOT NULL COMMENT '发起人ID',
  `status` char(1) DEFAULT '0' COMMENT '状态（0进行中 1已通过 2已驳回 3已撤销）',
  `current_node_ids` varchar(500) DEFAULT '' COMMENT '当前节点ID集合（逗号分隔，支持并行）',
  `variables` text COMMENT '流程变量（JSON，条件表达式求值使用）',
  `start_time` datetime DEFAULT NULL COMMENT '发起时间',
  `end_time` datetime DEFAULT NULL COMMENT '结束时间',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`instance_id`) USING BTREE,
  KEY `idx_definition` (`definition_id`) USING BTREE,
  UNIQUE KEY `uk_business` (`business_type`,`business_id`) USING BTREE,
  KEY `idx_initiator` (`initiator_id`,`business_type`) USING BTREE,
  KEY `idx_status` (`status`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='流程实例表';

-- ----------------------------
-- 27、流程任务表（实例节点，承载待办/已办/审批链路）
-- ----------------------------
CREATE TABLE `biz_flow_task` (
  `task_id` bigint NOT NULL COMMENT '任务ID',
  `instance_id` bigint NOT NULL COMMENT '流程实例ID',
  `node_id` bigint NOT NULL COMMENT '节点ID',
  `node_sort` int DEFAULT '0' COMMENT '节点排序（冗余，按此展示链路）',
  `assignee_id` bigint DEFAULT NULL COMMENT '当前处理人ID',
  `candidate_ids` varchar(500) DEFAULT '' COMMENT '候选处理人ID集合（逗号分隔，或签/待认领）',
  `original_assignee_id` bigint DEFAULT NULL COMMENT '原处理人ID（转办记录）',
  `parent_task_id` bigint DEFAULT NULL COMMENT '父任务ID（驳回回溯/会签子任务/转办链路）',
  `status` char(1) DEFAULT '0' COMMENT '状态（0待办 1已通过 2已驳回 3已转办 4已撤销 5未到达 6已跳过）',
  `comment_content` varchar(1000) DEFAULT '' COMMENT '审批意见',
  `assign_time` datetime DEFAULT NULL COMMENT '指派时间',
  `handle_time` datetime DEFAULT NULL COMMENT '处理时间',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`task_id`) USING BTREE,
  KEY `idx_instance` (`instance_id`) USING BTREE,
  KEY `idx_assignee_status` (`assignee_id`,`status`) USING BTREE,
  KEY `idx_parent` (`parent_task_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='流程任务表（实例节点，承载待办/已办/审批链路）';

-- ----------------------------
-- 28、审批任务拓展表（审批时上传的图片/附件等拓展数据）
-- ----------------------------
CREATE TABLE `biz_flow_task_ext` (
  `ext_id` bigint NOT NULL COMMENT '拓展ID',
  `task_id` bigint NOT NULL COMMENT '审批任务ID',
  `field_name` varchar(64) NOT NULL COMMENT '拓展字段名（如 image/attachment/customField）',
  `field_value` text COMMENT '拓展字段值（图片/附件URL或JSON）',
  `field_type` varchar(20) DEFAULT 'text' COMMENT '字段类型（text文本 image图片 file附件 json对象）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`ext_id`) USING BTREE,
  KEY `idx_task` (`task_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='审批任务拓展表（审批时上传的图片/附件等拓展数据）';

-- ----------------------------
-- 29、流程历史表
-- ----------------------------
CREATE TABLE `biz_flow_history` (
  `history_id` bigint NOT NULL COMMENT '历史ID',
  `instance_id` bigint NOT NULL COMMENT '流程实例ID',
  `task_id` bigint DEFAULT NULL COMMENT '任务ID',
  `node_id` bigint DEFAULT NULL COMMENT '节点ID',
  `node_name` varchar(100) DEFAULT '' COMMENT '节点名称（快照）',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人ID',
  `action` varchar(20) NOT NULL COMMENT '操作类型（submit发起 approve通过 reject驳回 transfer转办 cancel撤销）',
  `from_node_id` bigint DEFAULT NULL COMMENT '来源节点ID',
  `to_node_id` bigint DEFAULT NULL COMMENT '目标节点ID',
  `comment_content` varchar(1000) DEFAULT '' COMMENT '操作意见',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`history_id`) USING BTREE,
  KEY `idx_instance` (`instance_id`) USING BTREE,
  KEY `idx_operator` (`operator_id`,`action`) USING BTREE,
  KEY `idx_action` (`action`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='流程历史表';

-- ----------------------------
-- 30、流程条目判定表（一行 = 某任务对某业务条目的一次同意 / 驳回）
-- ----------------------------
CREATE TABLE `biz_flow_item_decision` (
    `decision_id` bigint NOT NULL COMMENT '判定记录ID',
    `task_id` bigint NOT NULL COMMENT '流程任务ID（biz_flow_task.task_id）',
    `item_id` bigint NOT NULL COMMENT '业务条目ID（业务侧主键）',
    `node_id` bigint NOT NULL COMMENT '审批节点ID（biz_flow_node.node_id）',
    `node_name` varchar(100) DEFAULT '' COMMENT '节点名称（快照）',
    `node_sort` bigint NOT NULL COMMENT '节点排序（快照，判定上级节点是否已驳回用）',
    `agree_flag` char(1) NOT NULL COMMENT '是否同意（Y同意 N驳回，字典 sys_yes_no）',
    `audit_remark` varchar(500) DEFAULT NULL COMMENT '审批意见',
    `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
    `create_by` bigint DEFAULT NULL COMMENT '创建者',
    `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    `update_by` bigint DEFAULT NULL COMMENT '更新者',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`decision_id`) USING BTREE,
    UNIQUE KEY `uk_task_item` (`task_id`, `item_id`) USING BTREE,
    KEY `idx_item` (`item_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='流程条目判定表（一行 = 某任务对某业务条目的一次同意/驳回）';

-- ----------------------------
-- 31、消息表（站内信，业务/流程消息通知）
-- ----------------------------
CREATE TABLE `sys_message` (
  `message_id` bigint NOT NULL COMMENT '消息ID',
  `receive_user_id` bigint NOT NULL COMMENT '接收人ID',
  `title` varchar(200) NOT NULL COMMENT '消息标题',
  `content` text COMMENT '消息内容',
  `message_type` char(1) DEFAULT '1' COMMENT '消息类型（1业务 2流程）',
  `business_type` char(1) DEFAULT '1' COMMENT '业务类型（1承包商管理 2隐患排查）',
  `business_id` varchar(64) DEFAULT '' COMMENT '业务ID（关联具体业务记录主键，与 biz_flow_instance.business_id 对齐）',
  `flow_task_id` bigint DEFAULT NULL COMMENT '流程任务ID（关联 biz_flow_task.task_id，仅流程类消息）',
  `pc_url` varchar(255) DEFAULT '' COMMENT 'PC端跳转地址',
  `app_url` varchar(255) DEFAULT '' COMMENT 'APP端跳转地址',
  `read_flag` char(1) DEFAULT '0' COMMENT '是否已读（0未读 1已读）',
  `read_time` datetime DEFAULT NULL COMMENT '阅读时间',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`message_id`) USING BTREE,
  KEY `idx_receive_user` (`receive_user_id`,`read_flag`) USING BTREE,
  KEY `idx_message_type` (`message_type`) USING BTREE,
  KEY `idx_business` (`business_type`,`business_id`) USING BTREE,
  KEY `idx_flow_task` (`flow_task_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='消息表（站内信，业务/流程消息通知）';

-- ----------------------------
-- 32、常用功能条目表
-- ----------------------------
CREATE TABLE `sys_quick_entry` (
  `entry_id` bigint NOT NULL COMMENT '条目ID',
  `entry_name` varchar(50) COLLATE utf8mb4_general_ci NOT NULL COMMENT '条目名称',
  `icon` bigint DEFAULT NULL COMMENT '图标（OSS ID，关联 sys_oss.oss_id）',
  `path` varchar(255) COLLATE utf8mb4_general_ci NOT NULL COMMENT '跳转地址（站内路由路径或外链URL）',
  `app_path` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '移动端路由（App 内跳转路径，选填）',
  `link_type` char(1) COLLATE utf8mb4_general_ci DEFAULT '0' COMMENT '跳转类型（0站内路由 1外链）',
  `perms` varchar(100) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '所需权限标识（为空则仅按路由可达性判断）',
  `is_default` char(1) COLLATE utf8mb4_general_ci DEFAULT 'N' COMMENT '是否默认展示（Y是 N否）',
  `order_num` int DEFAULT '0' COMMENT '显示顺序',
  `status` char(1) COLLATE utf8mb4_general_ci DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '备注',
  `del_flag` char(1) COLLATE utf8mb4_general_ci DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`entry_id`) USING BTREE,
  KEY `idx_status_default` (`status`,`is_default`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='常用功能条目表';

-- ----------------------------
-- 初始化-常用功能条目表数据
-- ----------------------------
insert into sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) values (2, '我的待办', null, '/flow/flowTodo', '0', null, 'Y', 2, '0', 100, 1, '2026-09-13 17:00:00', null, null, '该菜单无权限标识，仅按路由可达性判断', '0');
insert into sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) values (3, '我的已办', null, '/flow/flowDone', '0', null, 'Y', 3, '0', 100, 1, '2026-09-13 17:00:00', null, null, '该菜单无权限标识，仅按路由可达性判断', '0');
insert into sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) values (4, '我的发起', null, '/flow/flowInitiated', '0', null, 'Y', 4, '0', 100, 1, '2026-09-13 17:00:00', null, null, '该菜单无权限标识，仅按路由可达性判断', '0');
insert into sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) values (5, '用户管理', null, '/system/user', '0', 'system:user:list', 'Y', 5, '0', 100, 1, '2026-09-13 17:00:00', null, null, '', '0');
insert into sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) values (6, '部门管理', null, '/system/dept', '0', 'system:dept:list', 'Y', 6, '0', 100, 1, '2026-09-13 17:00:00', null, null, '', '0');
insert into sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) values (7, '角色管理', null, '/system/role', '0', 'system:role:list', 'Y', 7, '0', 100, 1, '2026-09-13 17:00:00', null, null, '', '0');
insert into sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) values (8, '菜单管理', null, '/system/menu', '0', 'system:menu:list', 'Y', 8, '0', 100, 1, '2026-09-13 17:00:00', null, null, '', '0');
insert into sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) values (9, '字典管理', null, '/system/dict', '0', 'system:dict:list', 'Y', 9, '0', 100, 1, '2026-09-13 17:00:00', null, null, '', '0');

-- ----------------------------
-- 33、用户常用功能个性化表
-- ----------------------------
CREATE TABLE `sys_user_quick_entry` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID（关联 sys_user.user_id）',
  `entry_id` bigint NOT NULL COMMENT '条目ID（关联 sys_quick_entry.entry_id）',
  `visible` char(1) COLLATE utf8mb4_general_ci DEFAULT '1' COMMENT '是否展示（0隐藏 1展示）',
  `order_num` int DEFAULT '0' COMMENT '用户自定义排序',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_user_entry` (`user_id`,`entry_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='用户常用功能个性化表';

-- ----------------------------
-- 34、多级配置表（配置树）
-- ----------------------------
CREATE TABLE `sys_config_tree` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `parent_id` bigint DEFAULT '0' COMMENT '父节点ID（顶层为 0）',
  `ancestors` varchar(500) DEFAULT '' COMMENT '祖级列表（逗号分隔，如 0,100,101）',
  `name` varchar(100) NOT NULL COMMENT '配置名称',
  `config_type` varchar(50) NOT NULL COMMENT '配置类型（配置域，同一 config_type 构成一棵树）',
  `config_key` varchar(100) DEFAULT NULL COMMENT '配置键（可为空；全局唯一，业务按配置键引用本节点）',
  `config_value` varchar(500) DEFAULT NULL COMMENT '配置值',
  `order_num` int DEFAULT '0' COMMENT '同级显示顺序',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_parent_id` (`parent_id`) USING BTREE,
  KEY `idx_config_type` (`config_type`) USING BTREE,
  UNIQUE KEY `uk_config_key` (`config_key`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='多级配置表（配置树）';

-- ----------------------------
-- 35、AI 配置表（一场景一行；功能总开关仍在 sys_config 的 ai.enabled）
-- ----------------------------
CREATE TABLE `biz_ai_config` (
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
-- 初始化-AI 配置表数据（默认配置，密钥为空；配好密钥后到参数设置开启 ai.enabled）
-- ----------------------------
insert into biz_ai_config (config_id, config_name, scene, base_url, api_key, model, system_prompt, temperature, max_tokens, history_rounds, request_timeout, rag_enabled, rag_top_k, rag_min_score, is_default, status, remark, create_dept, create_by, create_time, update_by, update_time, del_flag) values
(1, '默认配置', 'default', 'https://api.deepseek.com', '', 'deepseek-chat', '你是「YueX 管理系统」的智能客服助手，用简洁、友好的中文回答用户关于系统使用的提问。
要求：
1. 优先依据「知识库资料」回答；引用资料时不要改写菜单名、按钮名、数值和操作步骤；
2. 知识库没有覆盖的问题，如实说明，并建议联系人工客服或系统管理员，不要编造功能或操作路径；
3. 涉及账号、权限、数据安全的问题，提醒用户联系管理员处理；
4. 答案分点列出关键步骤，避免长篇大论。', 0.70, 1024, 10, 120, 'Y', 4, 0.25, 'Y', '0', '初始化默认配置', 100, 1, '2026-12-04 10:00:00', null, null, '0');

-- ----------------------------
-- 36、AI 会话表
-- ----------------------------
CREATE TABLE `biz_ai_conversation` (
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
-- 37、AI 消息表
-- ----------------------------
CREATE TABLE `biz_ai_message` (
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
-- 38、AI 知识库文档表
-- ----------------------------
CREATE TABLE `biz_ai_knowledge` (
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
-- 39、AI 知识库切片表（无逻辑删除：保存时物理删除重建）
-- ----------------------------
CREATE TABLE `biz_ai_knowledge_chunk` (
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

-- 管理员角色默认拥有全部菜单（超级管理员按角色判定另行放行）
insert into sys_role_menu (role_id, menu_id) select 2, menu_id from sys_menu;
