-- ----------------------------
-- Axdxa 安全生产管理系统 —— PostgreSQL 全量安装脚本（PostgreSQL 17，main 分支）
-- 对应 MySQL 基线：script/sql/ry_vue_5.X.sql（V5，2026-12-04；2026-12-17 修订）
-- 内容：与 MySQL 基线逐表对齐的 32 张表结构、主键/唯一约束/索引、表与列注释、基础种子数据。
-- 修订说明：2026-12-17 随 MySQL 基线移除 AI 智能客服模块（5 张 biz_ai_* 表、AI 菜单/权限、ai.enabled 配置）与示例模块 axdxa-demo（test_demo/test_tree 表、测试菜单），应用表 39 -> 32 张；并移除全部演示数据。
-- PostgreSQL 方言转换说明：
--   1) 应用表主键由应用雪花 ID（MyBatis-Plus ASSIGN_ID）生成，不使用自增；因此无 identity 序列。
--   2) tinyint(1) -> boolean（sys_role.menu_check_strictly / dept_check_strictly），tinyint -> smallint。
--   3) datetime -> timestamp（不带时区）；text/mediumtext/longtext -> text；
--      sys_notice.notice_content 在 Java 实体中为 String，MySQL longblob 按 text 映射，避免 bytea 与 StringTypeHandler 冲突。
--   4) PostgreSQL 的索引/约束名需在整个 schema 内唯一：跨表重名的索引加表名前缀（如 idx_sj_job_create_dt）；
--      sys_dict_type 的唯一键 dict_type 统一命名为 uk_sys_dict_type_dict_type；其余保持 MySQL 名称。
--   5) 种子数据保留 MySQL 基线的固定 ID、时间与文案；所有 INSERT 均显式列出列名，boolean 列种子值写 true/false。
-- 配套脚本（PostgreSQL，按顺序执行）：
--   1) script/sql/postgres/postgres_ry_vue_5.X.sql            （本文件，应用库基线）
--   2) script/sql/postgres/postgres_20261204_flow_audit_fix.sql （流程字段加宽与排序索引）
--   3) script/sql/postgres/postgres_ry_job.sql               （SnailJob 23 张 sj_* 表）
-- 执行方式（空库首次安装；连接参数见 application-dev.yml，dev 为 PostgreSQL 17.12 / 数据库 postgres）：
--   psql -U root -d postgres -v ON_ERROR_STOP=1 -f script/sql/postgres/postgres_ry_vue_5.X.sql
-- 说明：本脚本面向空库首次安装，重复执行会因对象已存在而失败；脚本在事务中执行，失败自动回滚。
-- ----------------------------

SET client_encoding = 'UTF8';
SET TIME ZONE 'Asia/Shanghai';

BEGIN;

-- ----------------------------
-- 1、sys_social（社会化关系表）
-- ----------------------------
CREATE TABLE sys_social (
    id                   bigint          NOT NULL,
    user_id              bigint          NOT NULL,
    auth_id              varchar(255)    NOT NULL,
    source               varchar(255)    NOT NULL,
    open_id              varchar(255),
    user_name            varchar(30)     NOT NULL,
    nick_name            varchar(30)     DEFAULT '',
    email                varchar(255)    DEFAULT '',
    avatar               varchar(500)    DEFAULT '',
    access_token         varchar(2000)   NOT NULL,
    expire_in            integer,
    refresh_token        varchar(255),
    access_code          varchar(2000),
    union_id             varchar(255),
    scope                varchar(255),
    token_type           varchar(255),
    id_token             varchar(2000),
    mac_algorithm        varchar(255),
    mac_key              varchar(255),
    code                 varchar(255),
    oauth_token          varchar(255),
    oauth_token_secret   varchar(255),
    create_dept          bigint,
    create_by            bigint,
    create_time          timestamp,
    update_by            bigint,
    update_time          timestamp,
    del_flag             char(1)         DEFAULT '0',
    CONSTRAINT pk_sys_social PRIMARY KEY (id)
);

COMMENT ON TABLE sys_social IS '社会化关系表';
COMMENT ON COLUMN sys_social.id IS '主键';
COMMENT ON COLUMN sys_social.user_id IS '用户ID';
COMMENT ON COLUMN sys_social.auth_id IS '平台+平台唯一id';
COMMENT ON COLUMN sys_social.source IS '用户来源';
COMMENT ON COLUMN sys_social.open_id IS '平台编号唯一id';
COMMENT ON COLUMN sys_social.user_name IS '登录账号';
COMMENT ON COLUMN sys_social.nick_name IS '用户昵称';
COMMENT ON COLUMN sys_social.email IS '用户邮箱';
COMMENT ON COLUMN sys_social.avatar IS '头像地址';
COMMENT ON COLUMN sys_social.access_token IS '用户的授权令牌';
COMMENT ON COLUMN sys_social.expire_in IS '用户的授权令牌的有效期，部分平台可能没有';
COMMENT ON COLUMN sys_social.refresh_token IS '刷新令牌，部分平台可能没有';
COMMENT ON COLUMN sys_social.access_code IS '平台的授权信息，部分平台可能没有';
COMMENT ON COLUMN sys_social.union_id IS '用户的 unionid';
COMMENT ON COLUMN sys_social.scope IS '授予的权限，部分平台可能没有';
COMMENT ON COLUMN sys_social.token_type IS '个别平台的授权信息，部分平台可能没有';
COMMENT ON COLUMN sys_social.id_token IS 'id token，部分平台可能没有';
COMMENT ON COLUMN sys_social.mac_algorithm IS '小米平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN sys_social.mac_key IS '小米平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN sys_social.code IS '用户的授权code，部分平台可能没有';
COMMENT ON COLUMN sys_social.oauth_token IS 'Twitter平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN sys_social.oauth_token_secret IS 'Twitter平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN sys_social.create_dept IS '创建部门';
COMMENT ON COLUMN sys_social.create_by IS '创建者';
COMMENT ON COLUMN sys_social.create_time IS '创建时间';
COMMENT ON COLUMN sys_social.update_by IS '更新者';
COMMENT ON COLUMN sys_social.update_time IS '更新时间';
COMMENT ON COLUMN sys_social.del_flag IS '删除标志（0代表存在 1代表删除）';

-- ----------------------------
-- 2、sys_dept（部门表）
-- ----------------------------
CREATE TABLE sys_dept (
    dept_id         bigint         NOT NULL,
    parent_id       bigint         DEFAULT 0,
    ancestors       varchar(500)   DEFAULT '',
    dept_name       varchar(30)    DEFAULT '',
    dept_category   varchar(100),
    order_num       integer        DEFAULT 0,
    leader          bigint,
    phone           varchar(11),
    email           varchar(50),
    status          char(1)        DEFAULT '0',
    del_flag        char(1)        DEFAULT '0',
    create_dept     bigint,
    create_by       bigint,
    create_time     timestamp,
    update_by       bigint,
    update_time     timestamp,
    CONSTRAINT pk_sys_dept PRIMARY KEY (dept_id)
);

COMMENT ON TABLE sys_dept IS '部门表';
COMMENT ON COLUMN sys_dept.dept_id IS '部门id';
COMMENT ON COLUMN sys_dept.parent_id IS '父部门id';
COMMENT ON COLUMN sys_dept.ancestors IS '祖级列表';
COMMENT ON COLUMN sys_dept.dept_name IS '部门名称';
COMMENT ON COLUMN sys_dept.dept_category IS '部门类别编码';
COMMENT ON COLUMN sys_dept.order_num IS '显示顺序';
COMMENT ON COLUMN sys_dept.leader IS '负责人';
COMMENT ON COLUMN sys_dept.phone IS '联系电话';
COMMENT ON COLUMN sys_dept.email IS '邮箱';
COMMENT ON COLUMN sys_dept.status IS '部门状态（0正常 1停用）';
COMMENT ON COLUMN sys_dept.del_flag IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN sys_dept.create_dept IS '创建部门';
COMMENT ON COLUMN sys_dept.create_by IS '创建者';
COMMENT ON COLUMN sys_dept.create_time IS '创建时间';
COMMENT ON COLUMN sys_dept.update_by IS '更新者';
COMMENT ON COLUMN sys_dept.update_time IS '更新时间';

-- 初始化-sys_dept 数据
INSERT INTO sys_dept (dept_id, parent_id, ancestors, dept_name, dept_category, order_num, leader, phone, email, status, del_flag, create_dept, create_by, create_time, update_by, update_time) VALUES (100, 0, '0', 'XXX科技', NULL, 0, NULL, '15888888888', 'xxx@qq.com', '0', '0', 100, 1, '2026-08-12 11:31:10', NULL, NULL);

-- ----------------------------
-- 3、sys_user（用户信息表）
-- ----------------------------
CREATE TABLE sys_user (
    user_id       bigint         NOT NULL,
    dept_id       bigint,
    user_name     varchar(30)    NOT NULL,
    nick_name     varchar(30)    NOT NULL,
    user_type     varchar(10)    DEFAULT 'app_user',
    email         varchar(50)    DEFAULT '',
    phonenumber   varchar(11)    DEFAULT '',
    sex           char(1)        DEFAULT '2',
    avatar        bigint,
    password      varchar(100)   DEFAULT '',
    status        char(1)        DEFAULT '0',
    del_flag      char(1)        DEFAULT '0',
    login_ip      varchar(128)   DEFAULT '',
    login_date    timestamp,
    create_dept   bigint,
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    remark        varchar(500),
    CONSTRAINT pk_sys_user PRIMARY KEY (user_id)
);

COMMENT ON TABLE sys_user IS '用户信息表';
COMMENT ON COLUMN sys_user.user_id IS '用户ID';
COMMENT ON COLUMN sys_user.dept_id IS '部门ID';
COMMENT ON COLUMN sys_user.user_name IS '用户账号';
COMMENT ON COLUMN sys_user.nick_name IS '用户昵称';
COMMENT ON COLUMN sys_user.user_type IS '用户类型（sys_user本企业用户/app_user散户）';
COMMENT ON COLUMN sys_user.email IS '用户邮箱';
COMMENT ON COLUMN sys_user.phonenumber IS '手机号码';
COMMENT ON COLUMN sys_user.sex IS '用户性别（0男 1女 2未知）';
COMMENT ON COLUMN sys_user.avatar IS '头像地址';
COMMENT ON COLUMN sys_user.password IS '密码';
COMMENT ON COLUMN sys_user.status IS '账号状态（0正常 1停用）';
COMMENT ON COLUMN sys_user.del_flag IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN sys_user.login_ip IS '最后登录IP';
COMMENT ON COLUMN sys_user.login_date IS '最后登录时间';
COMMENT ON COLUMN sys_user.create_dept IS '创建部门';
COMMENT ON COLUMN sys_user.create_by IS '创建者';
COMMENT ON COLUMN sys_user.create_time IS '创建时间';
COMMENT ON COLUMN sys_user.update_by IS '更新者';
COMMENT ON COLUMN sys_user.update_time IS '更新时间';
COMMENT ON COLUMN sys_user.remark IS '备注';

-- 初始化-sys_user 数据
INSERT INTO sys_user (user_id, dept_id, user_name, nick_name, user_type, email, phonenumber, sex, avatar, password, status, del_flag, login_ip, login_date, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1, 100, 'admin', '超管', 'sys_user', 'admin@example.com', '15888888888', '1', NULL, '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '0', '0', NULL, NULL, 100, 1, '2026-08-12 11:31:10', NULL, NULL, '管理员');

-- ----------------------------
-- 4、sys_post（岗位信息表）
-- ----------------------------
CREATE TABLE sys_post (
    post_id         bigint         NOT NULL,
    dept_id         bigint         NOT NULL,
    post_code       varchar(64)    NOT NULL,
    post_category   varchar(100),
    post_name       varchar(50)    NOT NULL,
    post_sort       integer        NOT NULL,
    status          char(1)        NOT NULL,
    create_dept     bigint,
    create_by       bigint,
    create_time     timestamp,
    update_by       bigint,
    update_time     timestamp,
    remark          varchar(500),
    CONSTRAINT pk_sys_post PRIMARY KEY (post_id)
);

COMMENT ON TABLE sys_post IS '岗位信息表';
COMMENT ON COLUMN sys_post.post_id IS '岗位ID';
COMMENT ON COLUMN sys_post.dept_id IS '部门id';
COMMENT ON COLUMN sys_post.post_code IS '岗位编码';
COMMENT ON COLUMN sys_post.post_category IS '岗位类别编码';
COMMENT ON COLUMN sys_post.post_name IS '岗位名称';
COMMENT ON COLUMN sys_post.post_sort IS '显示顺序';
COMMENT ON COLUMN sys_post.status IS '状态（0正常 1停用）';
COMMENT ON COLUMN sys_post.create_dept IS '创建部门';
COMMENT ON COLUMN sys_post.create_by IS '创建者';
COMMENT ON COLUMN sys_post.create_time IS '创建时间';
COMMENT ON COLUMN sys_post.update_by IS '更新者';
COMMENT ON COLUMN sys_post.update_time IS '更新时间';
COMMENT ON COLUMN sys_post.remark IS '备注';

-- 初始化-sys_post 数据
INSERT INTO sys_post (post_id, dept_id, post_code, post_category, post_name, post_sort, status, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1, 100, 'ceo', NULL, '董事长', 1, '0', 100, 1, '2026-08-12 11:31:10', NULL, NULL, '');

INSERT INTO sys_post (post_id, dept_id, post_code, post_category, post_name, post_sort, status, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2, 100, 'se', NULL, '项目经理', 2, '0', 100, 1, '2026-08-12 11:31:10', NULL, NULL, '');

INSERT INTO sys_post (post_id, dept_id, post_code, post_category, post_name, post_sort, status, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (3, 100, 'hr', NULL, '人力资源', 3, '0', 100, 1, '2026-08-12 11:31:10', NULL, NULL, '');

INSERT INTO sys_post (post_id, dept_id, post_code, post_category, post_name, post_sort, status, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (4, 100, 'user', NULL, '普通员工', 4, '0', 100, 1, '2026-08-12 11:31:10', NULL, NULL, '');

-- ----------------------------
-- 5、sys_role（角色信息表）
-- ----------------------------
CREATE TABLE sys_role (
    role_id               bigint         NOT NULL,
    role_name             varchar(30)    NOT NULL,
    role_key              varchar(100)   NOT NULL,
    role_sort             integer        NOT NULL,
    data_scope            char(1)        DEFAULT '1',
    menu_check_strictly   boolean        DEFAULT true,
    dept_check_strictly   boolean        DEFAULT true,
    status                char(1)        NOT NULL,
    del_flag              char(1)        DEFAULT '0',
    create_dept           bigint,
    create_by             bigint,
    create_time           timestamp,
    update_by             bigint,
    update_time           timestamp,
    remark                varchar(500),
    CONSTRAINT pk_sys_role PRIMARY KEY (role_id)
);

COMMENT ON TABLE sys_role IS '角色信息表';
COMMENT ON COLUMN sys_role.role_id IS '角色ID';
COMMENT ON COLUMN sys_role.role_name IS '角色名称';
COMMENT ON COLUMN sys_role.role_key IS '角色权限字符串';
COMMENT ON COLUMN sys_role.role_sort IS '显示顺序';
COMMENT ON COLUMN sys_role.data_scope IS '数据范围（1：全部数据权限 2：自定数据权限 3：本部门数据权限 4：本部门及以下数据权限 5：仅本人数据权限 6：部门及以下或本人数据权限）';
COMMENT ON COLUMN sys_role.menu_check_strictly IS '菜单树选择项是否关联显示';
COMMENT ON COLUMN sys_role.dept_check_strictly IS '部门树选择项是否关联显示';
COMMENT ON COLUMN sys_role.status IS '角色状态（0正常 1停用）';
COMMENT ON COLUMN sys_role.del_flag IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN sys_role.create_dept IS '创建部门';
COMMENT ON COLUMN sys_role.create_by IS '创建者';
COMMENT ON COLUMN sys_role.create_time IS '创建时间';
COMMENT ON COLUMN sys_role.update_by IS '更新者';
COMMENT ON COLUMN sys_role.update_time IS '更新时间';
COMMENT ON COLUMN sys_role.remark IS '备注';

-- 初始化-sys_role 数据
INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1, '超级管理员', 'superadmin', 1, '1', true, true, '0', '0', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '超级管理员');

INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2, '管理员', 'admin', 2, '1', true, true, '0', '0', 100, 1, '2026-12-03 14:50:00', NULL, NULL, '默认管理员角色（拥有全部菜单权限，菜单增删改仍仅超级管理员可操作）');

INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (3, '散户', 'app_user', 3, '5', true, true, '0', '0', 100, 1, '2026-12-03 14:50:00', NULL, NULL, '散户默认角色（用户端注册自动授予，不分配菜单）');

-- ----------------------------
-- 6、sys_menu（菜单权限表）
-- ----------------------------
CREATE TABLE sys_menu (
    menu_id       bigint         NOT NULL,
    menu_name     varchar(50)    NOT NULL,
    parent_id     bigint         DEFAULT 0,
    order_num     integer        DEFAULT 0,
    path          varchar(200)   DEFAULT '',
    component     varchar(255),
    query_param   varchar(255),
    is_frame      integer        DEFAULT 1,
    is_cache      integer        DEFAULT 0,
    menu_type     char(1)        DEFAULT '',
    visible       char(1)        DEFAULT '0',
    status        char(1)        DEFAULT '0',
    perms         varchar(100),
    icon          varchar(100)   DEFAULT '#',
    create_dept   bigint,
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    remark        varchar(500)   DEFAULT '',
    CONSTRAINT pk_sys_menu PRIMARY KEY (menu_id)
);

COMMENT ON TABLE sys_menu IS '菜单权限表';
COMMENT ON COLUMN sys_menu.menu_id IS '菜单ID';
COMMENT ON COLUMN sys_menu.menu_name IS '菜单名称';
COMMENT ON COLUMN sys_menu.parent_id IS '父菜单ID';
COMMENT ON COLUMN sys_menu.order_num IS '显示顺序';
COMMENT ON COLUMN sys_menu.path IS '路由地址';
COMMENT ON COLUMN sys_menu.component IS '组件路径';
COMMENT ON COLUMN sys_menu.query_param IS '路由参数';
COMMENT ON COLUMN sys_menu.is_frame IS '是否为外链（0是 1否）';
COMMENT ON COLUMN sys_menu.is_cache IS '是否缓存（0缓存 1不缓存）';
COMMENT ON COLUMN sys_menu.menu_type IS '菜单类型（M目录 C菜单 F按钮）';
COMMENT ON COLUMN sys_menu.visible IS '显示状态（0显示 1隐藏）';
COMMENT ON COLUMN sys_menu.status IS '菜单状态（0正常 1停用）';
COMMENT ON COLUMN sys_menu.perms IS '权限标识';
COMMENT ON COLUMN sys_menu.icon IS '菜单图标';
COMMENT ON COLUMN sys_menu.create_dept IS '创建部门';
COMMENT ON COLUMN sys_menu.create_by IS '创建者';
COMMENT ON COLUMN sys_menu.create_time IS '创建时间';
COMMENT ON COLUMN sys_menu.update_by IS '更新者';
COMMENT ON COLUMN sys_menu.update_time IS '更新时间';
COMMENT ON COLUMN sys_menu.remark IS '备注';

-- 初始化-sys_menu 数据
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1, '系统管理', 0, 48, 'system', NULL, '', 1, 0, 'M', '0', '0', '', 'system', 100, 1, '2026-08-12 11:31:11', 1, '2026-09-07 17:14:04', '系统管理目录');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2, '系统监控', 0, 49, 'monitor', NULL, '', 1, 0, 'M', '0', '0', '', 'monitor', 100, 1, '2026-08-12 11:31:11', 1, '2026-09-07 17:13:48', '系统监控目录');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (3, '系统工具', 0, 50, 'tool', NULL, '', 1, 0, 'M', '0', '0', '', 'tool', 100, 1, '2026-08-12 11:31:11', 1, '2026-09-07 17:12:59', '系统工具目录');


INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (100, '用户管理', 1, 1, 'user', 'system/user/index', '', 1, 0, 'C', '0', '0', 'system:user:list', 'user', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '用户管理菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (101, '角色管理', 1, 2, 'role', 'system/role/index', '', 1, 0, 'C', '0', '0', 'system:role:list', 'peoples', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '角色管理菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (102, '菜单管理', 1, 3, 'menu', 'system/menu/index', '', 1, 0, 'C', '0', '0', 'system:menu:list', 'tree-table', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '菜单管理菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (103, '部门管理', 1, 4, 'dept', 'system/dept/index', '', 1, 0, 'C', '0', '0', 'system:dept:list', 'tree', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '部门管理菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (104, '岗位管理', 1, 5, 'post', 'system/post/index', '', 1, 0, 'C', '0', '0', 'system:post:list', 'post', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '岗位管理菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (105, '字典管理', 1, 6, 'dict', 'system/dict/index', '', 1, 0, 'C', '0', '0', 'system:dict:list', 'dict', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '字典管理菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (106, '参数设置', 1, 7, 'config', 'system/config/index', '', 1, 0, 'C', '0', '0', 'system:config:list', 'edit', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '参数设置菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (107, '通知公告', 1, 8, 'notice', 'system/notice/index', '', 1, 0, 'C', '0', '1', 'system:notice:list', 'message', 100, 1, '2026-08-12 11:31:11', 1, '2026-09-13 17:45:14', '通知公告菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (108, '日志管理', 1, 9, 'log', '', '', 1, 0, 'M', '0', '0', '', 'log', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '日志管理菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (109, '在线用户', 2, 1, 'online', 'monitor/online/index', '', 1, 0, 'C', '0', '0', 'monitor:online:list', 'online', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '在线用户菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (113, '缓存监控', 2, 5, 'cache', 'monitor/cache/index', '', 1, 0, 'C', '0', '0', 'monitor:cache:list', 'redis', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '缓存监控菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (115, '代码生成', 3, 2, 'gen', 'tool/gen/index', '', 1, 0, 'C', '0', '0', 'tool:gen:list', 'code', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '代码生成菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (116, '修改生成配置', 3, 2, 'gen-edit/index/:tableId', 'tool/gen/editTable', '', 1, 1, 'C', '1', '0', 'tool:gen:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '/tool/gen');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (117, 'Admin监控', 2, 5, 'Admin', 'monitor/admin/index', '', 1, 0, 'C', '0', '0', 'monitor:admin:list', 'dashboard', 100, 1, '2026-08-12 11:31:11', NULL, NULL, 'Admin监控菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (118, '文件管理', 1, 10, 'oss', 'system/oss/index', '', 1, 0, 'C', '0', '0', 'system:oss:list', 'upload', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '文件管理菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (120, '任务调度中心', 2, 6, 'snailjob', 'monitor/snailjob/index', '', 1, 0, 'C', '0', '0', 'monitor:snailjob:list', 'job', 100, 1, '2026-08-12 11:31:11', NULL, NULL, 'SnailJob控制台菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (123, '客户端管理', 1, 11, 'client', 'system/client/index', '', 1, 0, 'C', '0', '0', 'system:client:list', 'international', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '客户端管理菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (130, '分配用户', 1, 2, 'role-auth/user/:roleId', 'system/role/authUser', '', 1, 1, 'C', '1', '0', 'system:role:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '/system/role');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (131, '分配角色', 1, 1, 'user-auth/role/:userId', 'system/user/authRole', '', 1, 1, 'C', '1', '0', 'system:user:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '/system/user');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (133, '文件配置管理', 1, 10, 'oss-config/index', 'system/oss/config', '', 1, 1, 'C', '1', '0', 'system:ossConfig:list', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '/system/oss');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (500, '操作日志', 108, 1, 'operlog', 'monitor/operlog/index', '', 1, 0, 'C', '0', '0', 'monitor:operlog:list', 'form', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '操作日志菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (501, '登录日志', 108, 2, 'logininfor', 'monitor/logininfor/index', '', 1, 0, 'C', '0', '0', 'monitor:logininfor:list', 'logininfor', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '登录日志菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1001, '用户查询', 100, 1, '', '', '', 1, 0, 'F', '0', '0', 'system:user:query', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1002, '用户新增', 100, 2, '', '', '', 1, 0, 'F', '0', '0', 'system:user:add', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1003, '用户修改', 100, 3, '', '', '', 1, 0, 'F', '0', '0', 'system:user:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1004, '用户删除', 100, 4, '', '', '', 1, 0, 'F', '0', '0', 'system:user:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1005, '用户导出', 100, 5, '', '', '', 1, 0, 'F', '0', '0', 'system:user:export', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1006, '用户导入', 100, 6, '', '', '', 1, 0, 'F', '0', '0', 'system:user:import', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1007, '重置密码', 100, 7, '', '', '', 1, 0, 'F', '0', '0', 'system:user:resetPwd', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1008, '角色查询', 101, 1, '', '', '', 1, 0, 'F', '0', '0', 'system:role:query', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1009, '角色新增', 101, 2, '', '', '', 1, 0, 'F', '0', '0', 'system:role:add', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1010, '角色修改', 101, 3, '', '', '', 1, 0, 'F', '0', '0', 'system:role:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1011, '角色删除', 101, 4, '', '', '', 1, 0, 'F', '0', '0', 'system:role:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1012, '角色导出', 101, 5, '', '', '', 1, 0, 'F', '0', '0', 'system:role:export', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1013, '菜单查询', 102, 1, '', '', '', 1, 0, 'F', '0', '0', 'system:menu:query', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1014, '菜单新增', 102, 2, '', '', '', 1, 0, 'F', '0', '0', 'system:menu:add', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1015, '菜单修改', 102, 3, '', '', '', 1, 0, 'F', '0', '0', 'system:menu:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1016, '菜单删除', 102, 4, '', '', '', 1, 0, 'F', '0', '0', 'system:menu:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1017, '部门查询', 100, 1, '', '', '', 1, 0, 'F', '0', '0', 'system:dept:query', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1018, '部门新增', 103, 2, '', '', '', 1, 0, 'F', '0', '0', 'system:dept:add', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1019, '部门修改', 103, 3, '', '', '', 1, 0, 'F', '0', '0', 'system:dept:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1020, '部门删除', 103, 4, '', '', '', 1, 0, 'F', '0', '0', 'system:dept:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1021, '岗位查询', 104, 1, '', '', '', 1, 0, 'F', '0', '0', 'system:post:query', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1022, '岗位新增', 104, 2, '', '', '', 1, 0, 'F', '0', '0', 'system:post:add', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1023, '岗位修改', 104, 3, '', '', '', 1, 0, 'F', '0', '0', 'system:post:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1024, '岗位删除', 104, 4, '', '', '', 1, 0, 'F', '0', '0', 'system:post:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1025, '岗位导出', 104, 5, '', '', '', 1, 0, 'F', '0', '0', 'system:post:export', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1026, '字典查询', 105, 1, '#', '', '', 1, 0, 'F', '0', '0', 'system:dict:query', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1027, '字典新增', 105, 2, '#', '', '', 1, 0, 'F', '0', '0', 'system:dict:add', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1028, '字典修改', 105, 3, '#', '', '', 1, 0, 'F', '0', '0', 'system:dict:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1029, '字典删除', 105, 4, '#', '', '', 1, 0, 'F', '0', '0', 'system:dict:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1030, '字典导出', 105, 5, '#', '', '', 1, 0, 'F', '0', '0', 'system:dict:export', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1031, '参数查询', 106, 1, '#', '', '', 1, 0, 'F', '0', '0', 'system:config:query', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1032, '参数新增', 106, 2, '#', '', '', 1, 0, 'F', '0', '0', 'system:config:add', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1033, '参数修改', 106, 3, '#', '', '', 1, 0, 'F', '0', '0', 'system:config:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1034, '参数删除', 106, 4, '#', '', '', 1, 0, 'F', '0', '0', 'system:config:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1035, '参数导出', 106, 5, '#', '', '', 1, 0, 'F', '0', '0', 'system:config:export', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1036, '公告查询', 107, 1, '#', '', '', 1, 0, 'F', '0', '0', 'system:notice:query', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1037, '公告新增', 107, 2, '#', '', '', 1, 0, 'F', '0', '0', 'system:notice:add', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1038, '公告修改', 107, 3, '#', '', '', 1, 0, 'F', '0', '0', 'system:notice:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1039, '公告删除', 107, 4, '#', '', '', 1, 0, 'F', '0', '0', 'system:notice:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1041, '操作删除', 500, 2, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:operlog:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1042, '日志导出', 500, 4, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:operlog:export', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1044, '登录删除', 501, 2, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:logininfor:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1045, '日志导出', 501, 3, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:logininfor:export', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1048, '单条强退', 109, 3, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:online:forceLogout', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1050, '账户解锁', 501, 4, '#', '', '', 1, 0, 'F', '0', '0', 'monitor:logininfor:unlock', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1055, '生成查询', 115, 1, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:query', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1056, '生成修改', 115, 2, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1057, '生成删除', 115, 3, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1058, '导入代码', 115, 2, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:import', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1059, '预览代码', 115, 4, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:preview', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1060, '生成代码', 115, 5, '#', '', '', 1, 0, 'F', '0', '0', 'tool:gen:code', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1061, '客户端管理查询', 123, 1, '#', '', '', 1, 0, 'F', '0', '0', 'system:client:query', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1062, '客户端管理新增', 123, 2, '#', '', '', 1, 0, 'F', '0', '0', 'system:client:add', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1063, '客户端管理修改', 123, 3, '#', '', '', 1, 0, 'F', '0', '0', 'system:client:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1064, '客户端管理删除', 123, 4, '#', '', '', 1, 0, 'F', '0', '0', 'system:client:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1065, '客户端管理导出', 123, 5, '#', '', '', 1, 0, 'F', '0', '0', 'system:client:export', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1601, '文件上传', 118, 2, '#', '', '', 1, 0, 'F', '0', '0', 'system:oss:upload', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1602, '文件下载', 118, 3, '#', '', '', 1, 0, 'F', '0', '0', 'system:oss:download', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1603, '文件删除', 118, 4, '#', '', '', 1, 0, 'F', '0', '0', 'system:oss:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1620, '配置列表', 118, 5, '#', '', '', 1, 0, 'F', '0', '0', 'system:ossConfig:list', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1621, '配置添加', 118, 6, '#', '', '', 1, 0, 'F', '0', '0', 'system:ossConfig:add', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1622, '配置编辑', 118, 6, '#', '', '', 1, 0, 'F', '0', '0', 'system:ossConfig:edit', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1623, '配置删除', 118, 6, '#', '', '', 1, 0, 'F', '0', '0', 'system:ossConfig:remove', '#', 100, 1, '2026-08-12 11:31:11', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096889215297806338, '流程管理', 0, 47, 'flow', NULL, NULL, 1, 0, 'M', '0', '0', NULL, 'swagger', 100, 1, '2026-09-07 17:12:02', 1, '2026-09-07 17:14:24', '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890549870813186, '流程定义', 2096889215297806338, 4, 'flowDefinition', 'biz/flow/flowDefinition/index', NULL, 1, 0, 'C', '0', '0', 'flow:flowDefinition:list', 'example', 100, 1, '2026-09-07 17:26:42', 1, '2026-09-08 14:06:20', '流程定义菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890549870813187, '流程定义查询', 2096890549870813186, 1, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowDefinition:query', '#', 100, 1, '2026-09-07 17:26:42', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890549870813188, '流程定义新增', 2096890549870813186, 2, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowDefinition:add', '#', 100, 1, '2026-09-07 17:26:42', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890549870813189, '流程定义修改', 2096890549870813186, 3, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowDefinition:edit', '#', 100, 1, '2026-09-07 17:26:42', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890549870813190, '流程定义删除', 2096890549870813186, 4, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowDefinition:remove', '#', 100, 1, '2026-09-07 17:26:42', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890549870813191, '流程定义导出', 2096890549870813186, 5, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowDefinition:export', '#', 100, 1, '2026-09-07 17:26:42', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890610780495874, '流程实例', 2096889215297806338, 5, 'flowInstance', 'biz/flow/flowInstance/index', NULL, 1, 0, 'C', '0', '0', 'flow:flowInstance:list', 'list', 100, 1, '2026-09-07 17:37:47', 1, '2026-09-08 14:06:13', '流程实例菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890610780495875, '流程实例查询', 2096890610780495874, 1, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowInstance:query', '#', 100, 1, '2026-09-07 17:37:47', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890610780495876, '流程实例新增', 2096890610780495874, 2, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowInstance:add', '#', 100, 1, '2026-09-07 17:37:47', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890610780495877, '流程实例修改', 2096890610780495874, 3, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowInstance:edit', '#', 100, 1, '2026-09-07 17:37:48', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890610780495878, '流程实例删除', 2096890610780495874, 4, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowInstance:remove', '#', 100, 1, '2026-09-07 17:37:48', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890610780495879, '流程实例导出', 2096890610780495874, 5, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowInstance:export', '#', 100, 1, '2026-09-07 17:37:48', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890626974703617, '流程节点查询', 2096890549870813186, 6, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowNode:list', '#', 100, 1, '2026-09-07 17:45:14', 1, '2026-10-24 10:00:00', '流程图节点列表（原「流程节点」页面权限）');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890626974703620, '流程节点修改', 2096890549870813186, 7, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowNode:edit', '#', 100, 1, '2026-09-07 17:45:14', 1, '2026-10-24 10:00:00', '流程图节点改名（原「流程节点」页按钮）');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890644997627906, '流程任务查询', 2096890610780495874, 6, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowTask:list', '#', 100, 1, '2026-09-07 17:49:56', 1, '2026-10-24 10:00:00', '查看链路 / 历史用（原「流程任务」页面权限）');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890650999676930, '流程历史查询', 2096890610780495874, 7, '#', '', NULL, 1, 0, 'F', '0', '0', 'flow:flowHistory:list', '#', 100, 1, '2026-09-07 17:55:41', 1, '2026-10-24 10:00:00', '查看历史抽屉用（原「流程历史」页面权限）');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890900000000001, '我的待办', 2096889215297806338, 1, 'flowTodo', 'biz/flow/flowTodo/index', NULL, 1, 0, 'C', '0', '0', NULL, 'form', 100, 1, '2026-09-07 20:56:51', 1, '2026-09-07 21:01:35', '我的待办');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890900000000002, '我的已办', 2096889215297806338, 2, 'flowDone', 'biz/flow/flowDone/index', NULL, 1, 0, 'C', '0', '0', NULL, 'finish', 100, 1, '2026-09-07 20:56:51', 1, '2026-09-07 21:01:47', '我的已办');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096890900000000003, '我的发起', 2096889215297806338, 3, 'flowInitiated', 'biz/flow/flowInitiated/index', NULL, 1, 0, 'C', '0', '0', NULL, 'edit', 100, 1, '2026-09-08 14:00:00', NULL, NULL, '我的发起');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2096891000000000001, '消息管理', 1, 13, 'message', 'system/message/index', NULL, 1, 0, 'C', '0', '0', 'system:message:list', 'message', 100, 1, '2026-09-08 20:22:09', 1, '2026-09-13 17:43:48', '消息通知目录');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2097301631324229635, '消息通知查询', 2096891000000000001, 1, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:message:query', '#', 100, 1, '2026-09-08 20:33:00', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2097301631324229636, '消息通知新增', 2096891000000000001, 2, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:message:add', '#', 100, 1, '2026-09-08 20:33:01', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2097301631324229637, '消息通知修改', 2096891000000000001, 3, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:message:edit', '#', 100, 1, '2026-09-08 20:33:01', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2097301631324229638, '消息通知删除', 2096891000000000001, 4, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:message:remove', '#', 100, 1, '2026-09-08 20:33:01', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2097301631324229639, '消息通知导出', 2096891000000000001, 5, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:message:export', '#', 100, 1, '2026-09-08 20:33:01', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2098960100687142920, '常用功能', 1, 12, 'quickEntry', 'system/quickEntry/index', NULL, 1, 0, 'C', '0', '0', 'system:quickEntry:list', 'star', 100, 1, '2026-09-13 11:00:00', NULL, NULL, '首页快捷入口配置');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2098960100687142921, '常用功能查询', 2098960100687142920, 1, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:quickEntry:query', '#', 100, 1, '2026-09-13 11:00:00', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2098960100687142922, '常用功能新增', 2098960100687142920, 2, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:quickEntry:add', '#', 100, 1, '2026-09-13 11:00:00', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2098960100687142923, '常用功能修改', 2098960100687142920, 3, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:quickEntry:edit', '#', 100, 1, '2026-09-13 11:00:00', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2098960100687142924, '常用功能删除', 2098960100687142920, 4, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:quickEntry:remove', '#', 100, 1, '2026-09-13 11:00:00', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2100885775614517250, '消息通知', 0, 9, 'notification', 'system/notification/index', NULL, 1, 0, 'C', '0', '0', '', 'message', 100, 1, '2026-09-18 17:52:56', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2101592458552754177, '多级配置', 1, 14, 'configTree', 'system/configTree/index', NULL, 1, 0, 'C', '0', '0', 'system:configTree:list', 'tree', 100, 1, '2026-09-20 16:41:34', NULL, NULL, '多级配置菜单');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2101592458552754178, '多级配置查询', 2101592458552754177, 1, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:configTree:query', '#', 100, 1, '2026-09-20 16:41:34', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2101592458552754179, '多级配置新增', 2101592458552754177, 2, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:configTree:add', '#', 100, 1, '2026-09-20 16:41:34', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2101592458552754180, '多级配置修改', 2101592458552754177, 3, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:configTree:edit', '#', 100, 1, '2026-09-20 16:41:34', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2101592458552754181, '多级配置删除', 2101592458552754177, 4, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:configTree:remove', '#', 100, 1, '2026-09-20 16:41:34', NULL, NULL, '');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2101592458552754182, '多级配置导出', 2101592458552754177, 5, '#', '', NULL, 1, 0, 'F', '0', '0', 'system:configTree:export', '#', 100, 1, '2026-09-20 16:41:34', NULL, NULL, '');

-- ----------------------------
-- 7、sys_user_role（用户和角色关联表）
-- ----------------------------
CREATE TABLE sys_user_role (
    user_id   bigint   NOT NULL,
    role_id   bigint   NOT NULL,
    CONSTRAINT pk_sys_user_role PRIMARY KEY (user_id, role_id)
);

COMMENT ON TABLE sys_user_role IS '用户和角色关联表';
COMMENT ON COLUMN sys_user_role.user_id IS '用户ID';
COMMENT ON COLUMN sys_user_role.role_id IS '角色ID';

-- 初始化-sys_user_role 数据
INSERT INTO sys_user_role (user_id, role_id) VALUES (1, 1);

-- ----------------------------
-- 8、sys_role_menu（角色和菜单关联表）
-- ----------------------------
CREATE TABLE sys_role_menu (
    role_id   bigint   NOT NULL,
    menu_id   bigint   NOT NULL,
    CONSTRAINT pk_sys_role_menu PRIMARY KEY (role_id, menu_id)
);

COMMENT ON TABLE sys_role_menu IS '角色和菜单关联表';
COMMENT ON COLUMN sys_role_menu.role_id IS '角色ID';
COMMENT ON COLUMN sys_role_menu.menu_id IS '菜单ID';

-- ----------------------------
-- 9、sys_role_dept（角色和部门关联表）
-- ----------------------------
CREATE TABLE sys_role_dept (
    role_id   bigint   NOT NULL,
    dept_id   bigint   NOT NULL,
    CONSTRAINT pk_sys_role_dept PRIMARY KEY (role_id, dept_id)
);

COMMENT ON TABLE sys_role_dept IS '角色和部门关联表';
COMMENT ON COLUMN sys_role_dept.role_id IS '角色ID';
COMMENT ON COLUMN sys_role_dept.dept_id IS '部门ID';

-- ----------------------------
-- 10、sys_user_post（用户与岗位关联表）
-- ----------------------------
CREATE TABLE sys_user_post (
    user_id   bigint   NOT NULL,
    post_id   bigint   NOT NULL,
    CONSTRAINT pk_sys_user_post PRIMARY KEY (user_id, post_id)
);

COMMENT ON TABLE sys_user_post IS '用户与岗位关联表';
COMMENT ON COLUMN sys_user_post.user_id IS '用户ID';
COMMENT ON COLUMN sys_user_post.post_id IS '岗位ID';

-- 初始化-sys_user_post 数据
INSERT INTO sys_user_post (user_id, post_id) VALUES (1, 1);

-- ----------------------------
-- 11、sys_oper_log（操作日志记录）
-- ----------------------------
CREATE TABLE sys_oper_log (
    oper_id          bigint          NOT NULL,
    title            varchar(50)     DEFAULT '',
    business_type    integer         DEFAULT 0,
    method           varchar(100)    DEFAULT '',
    request_method   varchar(10)     DEFAULT '',
    operator_type    integer         DEFAULT 0,
    oper_name        varchar(50)     DEFAULT '',
    dept_name        varchar(50)     DEFAULT '',
    oper_url         varchar(255)    DEFAULT '',
    oper_ip          varchar(128)    DEFAULT '',
    oper_location    varchar(255)    DEFAULT '',
    oper_param       varchar(4000)   DEFAULT '',
    json_result      varchar(4000)   DEFAULT '',
    status           integer         DEFAULT 0,
    error_msg        varchar(4000)   DEFAULT '',
    oper_time        timestamp,
    cost_time        bigint          DEFAULT 0,
    CONSTRAINT pk_sys_oper_log PRIMARY KEY (oper_id)
);

COMMENT ON TABLE sys_oper_log IS '操作日志记录';
COMMENT ON COLUMN sys_oper_log.oper_id IS '日志主键';
COMMENT ON COLUMN sys_oper_log.title IS '模块标题';
COMMENT ON COLUMN sys_oper_log.business_type IS '业务类型（0其它 1新增 2修改 3删除）';
COMMENT ON COLUMN sys_oper_log.method IS '方法名称';
COMMENT ON COLUMN sys_oper_log.request_method IS '请求方式';
COMMENT ON COLUMN sys_oper_log.operator_type IS '操作类别（0其它 1后台用户 2手机端用户）';
COMMENT ON COLUMN sys_oper_log.oper_name IS '操作人员';
COMMENT ON COLUMN sys_oper_log.dept_name IS '部门名称';
COMMENT ON COLUMN sys_oper_log.oper_url IS '请求URL';
COMMENT ON COLUMN sys_oper_log.oper_ip IS '主机地址';
COMMENT ON COLUMN sys_oper_log.oper_location IS '操作地点';
COMMENT ON COLUMN sys_oper_log.oper_param IS '请求参数';
COMMENT ON COLUMN sys_oper_log.json_result IS '返回参数';
COMMENT ON COLUMN sys_oper_log.status IS '操作状态（0正常 1异常）';
COMMENT ON COLUMN sys_oper_log.error_msg IS '错误消息';
COMMENT ON COLUMN sys_oper_log.oper_time IS '操作时间';
COMMENT ON COLUMN sys_oper_log.cost_time IS '消耗时间';

CREATE INDEX idx_sys_oper_log_bt ON sys_oper_log (business_type);
CREATE INDEX idx_sys_oper_log_s ON sys_oper_log (status);
CREATE INDEX idx_sys_oper_log_ot ON sys_oper_log (oper_time);

-- ----------------------------
-- 12、sys_dict_type（字典类型表）
-- ----------------------------
CREATE TABLE sys_dict_type (
    dict_id       bigint         NOT NULL,
    dict_name     varchar(100)   DEFAULT '',
    dict_type     varchar(100)   DEFAULT '',
    create_dept   bigint,
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    remark        varchar(500),
    CONSTRAINT pk_sys_dict_type PRIMARY KEY (dict_id),
    CONSTRAINT uk_sys_dict_type_dict_type UNIQUE (dict_type)
);

COMMENT ON TABLE sys_dict_type IS '字典类型表';
COMMENT ON COLUMN sys_dict_type.dict_id IS '字典主键';
COMMENT ON COLUMN sys_dict_type.dict_name IS '字典名称';
COMMENT ON COLUMN sys_dict_type.dict_type IS '字典类型';
COMMENT ON COLUMN sys_dict_type.create_dept IS '创建部门';
COMMENT ON COLUMN sys_dict_type.create_by IS '创建者';
COMMENT ON COLUMN sys_dict_type.create_time IS '创建时间';
COMMENT ON COLUMN sys_dict_type.update_by IS '更新者';
COMMENT ON COLUMN sys_dict_type.update_time IS '更新时间';
COMMENT ON COLUMN sys_dict_type.remark IS '备注';

-- 初始化-sys_dict_type 数据
INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1, '用户性别', 'sys_user_sex', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '用户性别列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2, '菜单状态', 'sys_show_hide', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '菜单状态列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (3, '系统开关', 'sys_normal_disable', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '系统开关列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (6, '系统是否', 'sys_yes_no', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '系统是否列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (7, '通知类型', 'sys_notice_type', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '通知类型列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (8, '通知状态', 'sys_notice_status', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '通知状态列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (9, '操作类型', 'sys_oper_type', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '操作类型列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (10, '系统状态', 'sys_common_status', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '登录状态列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (11, '授权类型', 'sys_grant_type', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '认证授权类型');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (12, '设备类型', 'sys_device_type', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '客户端设备类型');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (13, '用户类型', 'sys_user_type', 100, 1, '2026-09-05 15:52:54', NULL, NULL, '用户类型列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (16, '流程节点类型', 'biz_flow_node_type', 100, 1, '2026-09-07 20:06:13', NULL, NULL, '流程节点类型列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (17, '审批人类型', 'biz_flow_approver_type', 100, 1, '2026-09-07 20:06:14', NULL, NULL, '审批人类型列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (18, '审批方式', 'biz_flow_approve_mode', 100, 1, '2026-09-07 20:06:14', NULL, NULL, '审批方式列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (19, '流程状态', 'biz_flow_status', 100, 1, '2026-09-07 20:06:14', NULL, NULL, '流程定义状态列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (20, '流程实例状态', 'biz_flow_instance_status', 100, 1, '2026-09-07 20:06:14', NULL, NULL, '流程实例状态列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (21, '流程任务状态', 'biz_flow_task_status', 100, 1, '2026-09-07 20:06:14', NULL, NULL, '流程任务状态列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (22, '拓展字段类型', 'biz_flow_ext_field_type', 100, 1, '2026-09-07 20:06:14', NULL, NULL, '拓展字段类型列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (23, '历史操作类型', 'biz_flow_history_action', 100, 1, '2026-09-07 20:06:14', NULL, NULL, '历史操作类型列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (24, '流程业务类型', 'biz_flow_business_type', 100, 1, '2026-09-08 15:30:28', NULL, NULL, '流程业务类型列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (25, '消息类型', 'sys_message_type', 100, 1, '2026-09-08 20:22:08', NULL, NULL, '消息类型列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (26, '业务类型', 'biz_business_type', 100, 1, '2026-09-08 20:22:08', NULL, NULL, '业务类型列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (27, '消息已读状态', 'sys_message_read_flag', 100, 1, '2026-09-08 21:17:01', NULL, NULL, '消息已读状态列表');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (29, '常用功能跳转类型', 'sys_quick_entry_link_type', 100, 1, '2026-09-13 11:00:00', NULL, NULL, '常用功能跳转类型列表');

-- ----------------------------
-- 13、sys_dict_data（字典数据表）
-- ----------------------------
CREATE TABLE sys_dict_data (
    dict_code     bigint         NOT NULL,
    dict_sort     integer        DEFAULT 0,
    dict_label    varchar(100)   DEFAULT '',
    dict_value    varchar(100)   DEFAULT '',
    dict_type     varchar(100)   DEFAULT '',
    css_class     varchar(100),
    list_class    varchar(100),
    is_default    char(1)        DEFAULT 'N',
    create_dept   bigint,
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    remark        varchar(500),
    CONSTRAINT pk_sys_dict_data PRIMARY KEY (dict_code)
);

COMMENT ON TABLE sys_dict_data IS '字典数据表';
COMMENT ON COLUMN sys_dict_data.dict_code IS '字典编码';
COMMENT ON COLUMN sys_dict_data.dict_sort IS '字典排序';
COMMENT ON COLUMN sys_dict_data.dict_label IS '字典标签';
COMMENT ON COLUMN sys_dict_data.dict_value IS '字典键值';
COMMENT ON COLUMN sys_dict_data.dict_type IS '字典类型';
COMMENT ON COLUMN sys_dict_data.css_class IS '样式属性（其他样式扩展）';
COMMENT ON COLUMN sys_dict_data.list_class IS '表格回显样式';
COMMENT ON COLUMN sys_dict_data.is_default IS '是否默认（Y是 N否）';
COMMENT ON COLUMN sys_dict_data.create_dept IS '创建部门';
COMMENT ON COLUMN sys_dict_data.create_by IS '创建者';
COMMENT ON COLUMN sys_dict_data.create_time IS '创建时间';
COMMENT ON COLUMN sys_dict_data.update_by IS '更新者';
COMMENT ON COLUMN sys_dict_data.update_time IS '更新时间';
COMMENT ON COLUMN sys_dict_data.remark IS '备注';

-- 初始化-sys_dict_data 数据
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1, 1, '男', '0', 'sys_user_sex', '', '', 'Y', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '性别男');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2, 2, '女', '1', 'sys_user_sex', '', '', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '性别女');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (3, 3, '未知', '2', 'sys_user_sex', '', '', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '性别未知');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (4, 1, '显示', '0', 'sys_show_hide', '', 'primary', 'Y', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '显示菜单');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (5, 2, '隐藏', '1', 'sys_show_hide', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '隐藏菜单');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (6, 1, '正常', '0', 'sys_normal_disable', '', 'primary', 'Y', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '正常状态');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (7, 2, '停用', '1', 'sys_normal_disable', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '停用状态');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (12, 1, '是', 'Y', 'sys_yes_no', '', 'primary', 'Y', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '系统默认是');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (13, 2, '否', 'N', 'sys_yes_no', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '系统默认否');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (14, 1, '通知', '1', 'sys_notice_type', '', 'warning', 'Y', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '通知');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (15, 2, '公告', '2', 'sys_notice_type', '', 'success', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '公告');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (16, 1, '正常', '0', 'sys_notice_status', '', 'primary', 'Y', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '正常状态');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (17, 2, '关闭', '1', 'sys_notice_status', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '关闭状态');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (18, 1, '新增', '1', 'sys_oper_type', '', 'info', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '新增操作');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (19, 2, '修改', '2', 'sys_oper_type', '', 'info', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '修改操作');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (20, 3, '删除', '3', 'sys_oper_type', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '删除操作');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (21, 4, '授权', '4', 'sys_oper_type', '', 'primary', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '授权操作');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (22, 5, '导出', '5', 'sys_oper_type', '', 'warning', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '导出操作');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (23, 6, '导入', '6', 'sys_oper_type', '', 'warning', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '导入操作');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (24, 7, '强退', '7', 'sys_oper_type', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '强退操作');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (25, 8, '生成代码', '8', 'sys_oper_type', '', 'warning', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '生成操作');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (26, 9, '清空数据', '9', 'sys_oper_type', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '清空操作');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (27, 1, '成功', '0', 'sys_common_status', '', 'primary', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '正常状态');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (28, 2, '失败', '1', 'sys_common_status', '', 'danger', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '停用状态');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (29, 99, '其他', '0', 'sys_oper_type', '', 'info', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '其他操作');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (30, 0, '密码认证', 'password', 'sys_grant_type', 'el-check-tag', 'default', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '密码认证');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (31, 0, '短信认证', 'sms', 'sys_grant_type', 'el-check-tag', 'default', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '短信认证');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (32, 0, '邮件认证', 'email', 'sys_grant_type', 'el-check-tag', 'default', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '邮件认证');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (33, 0, '小程序认证', 'xcx', 'sys_grant_type', 'el-check-tag', 'default', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '小程序认证');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (34, 0, '三方登录认证', 'social', 'sys_grant_type', 'el-check-tag', 'default', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '三方登录认证');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (35, 0, 'PC', 'pc', 'sys_device_type', '', 'default', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, 'PC');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (36, 0, '安卓', 'android', 'sys_device_type', '', 'default', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '安卓');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (37, 0, 'iOS', 'ios', 'sys_device_type', '', 'default', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, 'iOS');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (38, 0, '小程序', 'xcx', 'sys_device_type', '', 'default', 'N', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '小程序');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (39, 0, '本企业用户', 'sys_user', 'sys_user_type', '', 'primary', 'Y', 100, 1, '2026-09-05 15:52:58', NULL, NULL, '本企业用户');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (40, 1, '散户', 'app_user', 'sys_user_type', '', 'default', 'N', 100, 1, '2026-09-05 15:52:42', NULL, NULL, '散户');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (46, 0, '开始', '0', 'biz_flow_node_type', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:26', NULL, NULL, '开始节点');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (47, 1, '审批', '1', 'biz_flow_node_type', '', 'success', 'N', 100, 1, '2026-09-07 20:09:26', NULL, NULL, '审批节点');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (48, 2, '结束', '2', 'biz_flow_node_type', '', 'info', 'N', 100, 1, '2026-09-07 20:09:26', NULL, NULL, '结束节点');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (49, 0, '指定成员', 'user', 'biz_flow_approver_type', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:26', NULL, NULL, '指定成员');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (50, 1, '指定角色', 'role', 'biz_flow_approver_type', '', 'success', 'N', 100, 1, '2026-09-07 20:09:26', NULL, NULL, '指定角色');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (51, 2, '表达式', 'expr', 'biz_flow_approver_type', '', 'warning', 'N', 100, 1, '2026-09-07 20:09:26', NULL, NULL, '表达式');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (52, 0, '单人', 'single', 'biz_flow_approve_mode', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:26', NULL, NULL, '单人');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (53, 1, '会签', 'all', 'biz_flow_approve_mode', '', 'success', 'N', 100, 1, '2026-09-07 20:09:26', NULL, NULL, '会签');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (54, 2, '或签', 'any', 'biz_flow_approve_mode', '', 'warning', 'N', 100, 1, '2026-09-07 20:09:26', NULL, NULL, '或签');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (55, 0, '启用', '0', 'biz_flow_status', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:26', NULL, NULL, '启用');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (56, 1, '停用', '1', 'biz_flow_status', '', 'danger', 'N', 100, 1, '2026-09-07 20:09:26', NULL, NULL, '停用');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (57, 0, '进行中', '0', 'biz_flow_instance_status', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '进行中');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (58, 1, '已通过', '1', 'biz_flow_instance_status', '', 'success', 'N', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '已通过');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (59, 2, '已驳回', '2', 'biz_flow_instance_status', '', 'danger', 'N', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '已驳回');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (60, 3, '已撤销', '3', 'biz_flow_instance_status', '', 'info', 'N', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '已撤销');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (61, 0, '待办', '0', 'biz_flow_task_status', '', 'warning', 'Y', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '待办');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (62, 1, '已通过', '1', 'biz_flow_task_status', '', 'success', 'N', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '已通过');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (63, 2, '已驳回', '2', 'biz_flow_task_status', '', 'danger', 'N', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '已驳回');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (64, 3, '已转办', '3', 'biz_flow_task_status', '', 'info', 'N', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '已转办');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (65, 4, '已撤销', '4', 'biz_flow_task_status', '', 'info', 'N', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '已撤销');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (66, 5, '未到达', '5', 'biz_flow_task_status', '', 'info', 'N', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '未到达');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (67, 6, '已跳过', '6', 'biz_flow_task_status', '', 'info', 'N', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '已跳过');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (68, 0, '文本', 'text', 'biz_flow_ext_field_type', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '文本');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (69, 1, '图片', 'image', 'biz_flow_ext_field_type', '', 'success', 'N', 100, 1, '2026-09-07 20:09:27', NULL, NULL, '图片');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (70, 2, '附件', 'file', 'biz_flow_ext_field_type', '', 'warning', 'N', 100, 1, '2026-09-07 20:09:28', NULL, NULL, '附件');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (71, 3, 'JSON对象', 'json', 'biz_flow_ext_field_type', '', 'info', 'N', 100, 1, '2026-09-07 20:09:28', NULL, NULL, 'JSON对象');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (72, 0, '发起', 'submit', 'biz_flow_history_action', '', 'primary', 'Y', 100, 1, '2026-09-07 20:09:28', NULL, NULL, '发起');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (73, 1, '通过', 'approve', 'biz_flow_history_action', '', 'success', 'N', 100, 1, '2026-09-07 20:09:28', NULL, NULL, '通过');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (74, 2, '驳回', 'reject', 'biz_flow_history_action', '', 'danger', 'N', 100, 1, '2026-09-07 20:09:28', NULL, NULL, '驳回');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (75, 3, '转办', 'transfer', 'biz_flow_history_action', '', 'warning', 'N', 100, 1, '2026-09-07 20:09:28', NULL, NULL, '转办');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (76, 4, '撤销', 'cancel', 'biz_flow_history_action', '', 'info', 'N', 100, 1, '2026-09-07 20:09:28', NULL, NULL, '撤销');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (77, 5, '重新提交', 'resubmit', 'biz_flow_history_action', '', 'primary', 'N', 100, 1, '2026-09-08 14:01:08', NULL, NULL, '重新提交');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (80, 0, '业务', '1', 'sys_message_type', '', 'primary', 'Y', 100, 1, '2026-09-08 20:22:08', NULL, NULL, '业务消息');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (81, 1, '流程', '2', 'sys_message_type', '', 'success', 'N', 100, 1, '2026-09-08 20:22:08', NULL, NULL, '流程消息');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (84, 0, '未读', '0', 'sys_message_read_flag', '', 'warning', 'Y', 100, 1, '2026-09-08 21:17:01', NULL, NULL, '未读');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (85, 1, '已读', '1', 'sys_message_read_flag', '', 'success', 'N', 100, 1, '2026-09-08 21:17:01', NULL, NULL, '已读');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (88, 1, '站内路由', '0', 'sys_quick_entry_link_type', '', 'primary', 'Y', 100, 1, '2026-09-13 11:00:00', NULL, NULL, '站内路由');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (89, 2, '外链', '1', 'sys_quick_entry_link_type', '', 'warning', 'N', 100, 1, '2026-09-13 11:00:00', NULL, NULL, '外链地址');

-- ----------------------------
-- 14、sys_config（参数配置表）
-- ----------------------------
CREATE TABLE sys_config (
    config_id      bigint         NOT NULL,
    config_name    varchar(100)   DEFAULT '',
    config_key     varchar(100)   DEFAULT '',
    config_value   varchar(500)   DEFAULT '',
    config_type    char(1)        DEFAULT 'N',
    create_dept    bigint,
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    remark         varchar(500),
    CONSTRAINT pk_sys_config PRIMARY KEY (config_id)
);

COMMENT ON TABLE sys_config IS '参数配置表';
COMMENT ON COLUMN sys_config.config_id IS '参数主键';
COMMENT ON COLUMN sys_config.config_name IS '参数名称';
COMMENT ON COLUMN sys_config.config_key IS '参数键名';
COMMENT ON COLUMN sys_config.config_value IS '参数键值';
COMMENT ON COLUMN sys_config.config_type IS '系统内置（Y是 N否）';
COMMENT ON COLUMN sys_config.create_dept IS '创建部门';
COMMENT ON COLUMN sys_config.create_by IS '创建者';
COMMENT ON COLUMN sys_config.create_time IS '创建时间';
COMMENT ON COLUMN sys_config.update_by IS '更新者';
COMMENT ON COLUMN sys_config.update_time IS '更新时间';
COMMENT ON COLUMN sys_config.remark IS '备注';

-- 初始化-sys_config 数据
INSERT INTO sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1, '主框架页-默认皮肤样式名称', 'sys.index.skinName', 'skin-blue', 'Y', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '蓝色 skin-blue、绿色 skin-green、紫色 skin-purple、红色 skin-red、黄色 skin-yellow');

INSERT INTO sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2, '用户管理-账号初始密码', 'sys.user.initPassword', '123456', 'Y', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '初始化密码 123456');

INSERT INTO sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (3, '主框架页-侧边栏主题', 'sys.index.sideTheme', 'theme-dark', 'Y', 100, 1, '2026-08-12 11:31:14', 1, '2026-08-12 14:22:22', '深色主题theme-dark，浅色主题theme-light');

INSERT INTO sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (5, '账号自助-是否开启用户注册功能', 'sys.account.registerUser', 'false', 'Y', 100, 1, '2026-08-12 11:31:14', NULL, NULL, '是否开启注册用户功能（true开启，false关闭）');

INSERT INTO sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (11, 'OSS预览列表资源开关', 'sys.oss.previewListResource', 'true', 'Y', 100, 1, '2026-08-12 11:31:14', NULL, NULL, 'true:开启, false:关闭');

INSERT INTO sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (12, '移动端版本策略', 'app.version', '{"android":{"minCode":0,"versionName":"1.0.0","url":""},"ios":{"minCode":0,"versionName":"1.0.0","url":""},"h5":{"minCode":0}}', 'N', 100, 1, '2026-11-17 10:00:00', NULL, NULL, '低于 minCode 的客户端强制更新；minCode=0 表示该平台不强制');

INSERT INTO sys_config (config_id, config_name, config_key, config_value, config_type, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (13, '用户管理-初始密码强制修改开关', 'sys.user.forceChangeInitPwd', 'true', 'Y', 100, 1, '2026-11-27 10:00:00', NULL, NULL, 'true：登录密码为初始密码时强制先修改；false：不强制（参数设置页可改）');

-- ----------------------------
-- 15、sys_logininfor（系统访问记录）
-- ----------------------------
CREATE TABLE sys_logininfor (
    info_id          bigint         NOT NULL,
    user_name        varchar(50)    DEFAULT '',
    client_key       varchar(32)    DEFAULT '',
    device_type      varchar(32)    DEFAULT '',
    ipaddr           varchar(128)   DEFAULT '',
    login_location   varchar(255)   DEFAULT '',
    browser          varchar(50)    DEFAULT '',
    os               varchar(50)    DEFAULT '',
    status           char(1)        DEFAULT '0',
    msg              varchar(255)   DEFAULT '',
    login_time       timestamp,
    CONSTRAINT pk_sys_logininfor PRIMARY KEY (info_id)
);

COMMENT ON TABLE sys_logininfor IS '系统访问记录';
COMMENT ON COLUMN sys_logininfor.info_id IS '访问ID';
COMMENT ON COLUMN sys_logininfor.user_name IS '用户账号';
COMMENT ON COLUMN sys_logininfor.client_key IS '客户端';
COMMENT ON COLUMN sys_logininfor.device_type IS '设备类型';
COMMENT ON COLUMN sys_logininfor.ipaddr IS '登录IP地址';
COMMENT ON COLUMN sys_logininfor.login_location IS '登录地点';
COMMENT ON COLUMN sys_logininfor.browser IS '浏览器类型';
COMMENT ON COLUMN sys_logininfor.os IS '操作系统';
COMMENT ON COLUMN sys_logininfor.status IS '登录状态（0成功 1失败）';
COMMENT ON COLUMN sys_logininfor.msg IS '提示消息';
COMMENT ON COLUMN sys_logininfor.login_time IS '访问时间';

CREATE INDEX idx_sys_logininfor_s ON sys_logininfor (status);
CREATE INDEX idx_sys_logininfor_lt ON sys_logininfor (login_time);

-- ----------------------------
-- 16、sys_notice（通知公告表）
-- ----------------------------
CREATE TABLE sys_notice (
    notice_id        bigint         NOT NULL,
    notice_title     varchar(50)    NOT NULL,
    notice_type      char(1)        NOT NULL,
    notice_content   text,
    status           char(1)        DEFAULT '0',
    create_dept      bigint,
    create_by        bigint,
    create_time      timestamp,
    update_by        bigint,
    update_time      timestamp,
    remark           varchar(255),
    CONSTRAINT pk_sys_notice PRIMARY KEY (notice_id)
);

COMMENT ON TABLE sys_notice IS '通知公告表';
COMMENT ON COLUMN sys_notice.notice_id IS '公告ID';
COMMENT ON COLUMN sys_notice.notice_title IS '公告标题';
COMMENT ON COLUMN sys_notice.notice_type IS '公告类型（1通知 2公告）';
COMMENT ON COLUMN sys_notice.notice_content IS '公告内容';
COMMENT ON COLUMN sys_notice.status IS '公告状态（0正常 1关闭）';
COMMENT ON COLUMN sys_notice.create_dept IS '创建部门';
COMMENT ON COLUMN sys_notice.create_by IS '创建者';
COMMENT ON COLUMN sys_notice.create_time IS '创建时间';
COMMENT ON COLUMN sys_notice.update_by IS '更新者';
COMMENT ON COLUMN sys_notice.update_time IS '更新时间';
COMMENT ON COLUMN sys_notice.remark IS '备注';

-- ----------------------------
-- 17、gen_table（代码生成业务表）
-- ----------------------------
CREATE TABLE gen_table (
    table_id            bigint          NOT NULL,
    data_name           varchar(200)    DEFAULT '',
    table_name          varchar(200)    DEFAULT '',
    table_comment       varchar(500)    DEFAULT '',
    sub_table_name      varchar(64),
    sub_table_fk_name   varchar(64),
    class_name          varchar(100)    DEFAULT '',
    tpl_category        varchar(200)    DEFAULT 'crud',
    package_name        varchar(100),
    module_name         varchar(30),
    business_name       varchar(30),
    function_name       varchar(50),
    function_author     varchar(50),
    gen_type            char(1)         DEFAULT '0',
    gen_path            varchar(200)    DEFAULT '/',
    options             varchar(1000),
    create_dept         bigint,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    remark              varchar(500),
    CONSTRAINT pk_gen_table PRIMARY KEY (table_id)
);

COMMENT ON TABLE gen_table IS '代码生成业务表';
COMMENT ON COLUMN gen_table.table_id IS '编号';
COMMENT ON COLUMN gen_table.data_name IS '数据源名称';
COMMENT ON COLUMN gen_table.table_name IS '表名称';
COMMENT ON COLUMN gen_table.table_comment IS '表描述';
COMMENT ON COLUMN gen_table.sub_table_name IS '关联子表的表名';
COMMENT ON COLUMN gen_table.sub_table_fk_name IS '子表关联的外键名';
COMMENT ON COLUMN gen_table.class_name IS '实体类名称';
COMMENT ON COLUMN gen_table.tpl_category IS '使用的模板（crud单表操作 tree树表操作）';
COMMENT ON COLUMN gen_table.package_name IS '生成包路径';
COMMENT ON COLUMN gen_table.module_name IS '生成模块名';
COMMENT ON COLUMN gen_table.business_name IS '生成业务名';
COMMENT ON COLUMN gen_table.function_name IS '生成功能名';
COMMENT ON COLUMN gen_table.function_author IS '生成功能作者';
COMMENT ON COLUMN gen_table.gen_type IS '生成代码方式（0zip压缩包 1自定义路径）';
COMMENT ON COLUMN gen_table.gen_path IS '生成路径（不填默认项目路径）';
COMMENT ON COLUMN gen_table.options IS '其它生成选项';
COMMENT ON COLUMN gen_table.create_dept IS '创建部门';
COMMENT ON COLUMN gen_table.create_by IS '创建者';
COMMENT ON COLUMN gen_table.create_time IS '创建时间';
COMMENT ON COLUMN gen_table.update_by IS '更新者';
COMMENT ON COLUMN gen_table.update_time IS '更新时间';
COMMENT ON COLUMN gen_table.remark IS '备注';

-- ----------------------------
-- 18、gen_table_column（代码生成业务表字段）
-- ----------------------------
CREATE TABLE gen_table_column (
    column_id        bigint         NOT NULL,
    table_id         bigint,
    column_name      varchar(200),
    column_comment   varchar(500),
    column_type      varchar(100),
    java_type        varchar(500),
    java_field       varchar(200),
    is_pk            char(1),
    is_increment     char(1),
    is_required      char(1),
    is_insert        char(1),
    is_edit          char(1),
    is_list          char(1),
    is_query         char(1),
    query_type       varchar(200)   DEFAULT 'EQ',
    html_type        varchar(200),
    dict_type        varchar(200)   DEFAULT '',
    sort             integer,
    create_dept      bigint,
    create_by        bigint,
    create_time      timestamp,
    update_by        bigint,
    update_time      timestamp,
    CONSTRAINT pk_gen_table_column PRIMARY KEY (column_id)
);

COMMENT ON TABLE gen_table_column IS '代码生成业务表字段';
COMMENT ON COLUMN gen_table_column.column_id IS '编号';
COMMENT ON COLUMN gen_table_column.table_id IS '归属表编号';
COMMENT ON COLUMN gen_table_column.column_name IS '列名称';
COMMENT ON COLUMN gen_table_column.column_comment IS '列描述';
COMMENT ON COLUMN gen_table_column.column_type IS '列类型';
COMMENT ON COLUMN gen_table_column.java_type IS 'JAVA类型';
COMMENT ON COLUMN gen_table_column.java_field IS 'JAVA字段名';
COMMENT ON COLUMN gen_table_column.is_pk IS '是否主键（1是）';
COMMENT ON COLUMN gen_table_column.is_increment IS '是否自增（1是）';
COMMENT ON COLUMN gen_table_column.is_required IS '是否必填（1是）';
COMMENT ON COLUMN gen_table_column.is_insert IS '是否为插入字段（1是）';
COMMENT ON COLUMN gen_table_column.is_edit IS '是否编辑字段（1是）';
COMMENT ON COLUMN gen_table_column.is_list IS '是否列表字段（1是）';
COMMENT ON COLUMN gen_table_column.is_query IS '是否查询字段（1是）';
COMMENT ON COLUMN gen_table_column.query_type IS '查询方式（等于、不等于、大于、小于、范围）';
COMMENT ON COLUMN gen_table_column.html_type IS '显示类型（文本框、文本域、下拉框、复选框、单选框、日期控件）';
COMMENT ON COLUMN gen_table_column.dict_type IS '字典类型';
COMMENT ON COLUMN gen_table_column.sort IS '排序';
COMMENT ON COLUMN gen_table_column.create_dept IS '创建部门';
COMMENT ON COLUMN gen_table_column.create_by IS '创建者';
COMMENT ON COLUMN gen_table_column.create_time IS '创建时间';
COMMENT ON COLUMN gen_table_column.update_by IS '更新者';
COMMENT ON COLUMN gen_table_column.update_time IS '更新时间';

-- ----------------------------
-- 19、sys_oss（OSS对象存储表）
-- ----------------------------
CREATE TABLE sys_oss (
    oss_id          bigint         NOT NULL,
    file_name       varchar(255)   NOT NULL DEFAULT '',
    original_name   varchar(255)   NOT NULL DEFAULT '',
    file_suffix     varchar(10)    NOT NULL DEFAULT '',
    url             varchar(500)   NOT NULL,
    ext1            text,
    create_dept     bigint,
    create_time     timestamp,
    create_by       bigint,
    update_time     timestamp,
    update_by       bigint,
    service         varchar(20)    NOT NULL DEFAULT 'minio',
    CONSTRAINT pk_sys_oss PRIMARY KEY (oss_id)
);

COMMENT ON TABLE sys_oss IS 'OSS对象存储表';
COMMENT ON COLUMN sys_oss.oss_id IS '对象存储主键';
COMMENT ON COLUMN sys_oss.file_name IS '文件名';
COMMENT ON COLUMN sys_oss.original_name IS '原名';
COMMENT ON COLUMN sys_oss.file_suffix IS '文件后缀名';
COMMENT ON COLUMN sys_oss.url IS 'URL地址';
COMMENT ON COLUMN sys_oss.ext1 IS '扩展字段';
COMMENT ON COLUMN sys_oss.create_dept IS '创建部门';
COMMENT ON COLUMN sys_oss.create_time IS '创建时间';
COMMENT ON COLUMN sys_oss.create_by IS '上传人';
COMMENT ON COLUMN sys_oss.update_time IS '更新时间';
COMMENT ON COLUMN sys_oss.update_by IS '更新人';
COMMENT ON COLUMN sys_oss.service IS '服务商';

-- ----------------------------
-- 20、sys_oss_config（对象存储配置表）
-- ----------------------------
CREATE TABLE sys_oss_config (
    oss_config_id   bigint         NOT NULL,
    config_key      varchar(20)    NOT NULL DEFAULT '',
    access_key      varchar(255)   DEFAULT '',
    secret_key      varchar(255)   DEFAULT '',
    bucket_name     varchar(255)   DEFAULT '',
    prefix          varchar(255)   DEFAULT '',
    endpoint        varchar(255)   DEFAULT '',
    domain          varchar(255)   DEFAULT '',
    is_https        char(1)        DEFAULT 'N',
    region          varchar(255)   DEFAULT '',
    access_policy   char(1)        NOT NULL DEFAULT '1',
    status          char(1)        DEFAULT '1',
    ext1            varchar(255)   DEFAULT '',
    create_dept     bigint,
    create_by       bigint,
    create_time     timestamp,
    update_by       bigint,
    update_time     timestamp,
    remark          varchar(500),
    CONSTRAINT pk_sys_oss_config PRIMARY KEY (oss_config_id)
);

COMMENT ON TABLE sys_oss_config IS '对象存储配置表';
COMMENT ON COLUMN sys_oss_config.oss_config_id IS '主键';
COMMENT ON COLUMN sys_oss_config.config_key IS '配置key';
COMMENT ON COLUMN sys_oss_config.access_key IS 'accessKey';
COMMENT ON COLUMN sys_oss_config.secret_key IS '秘钥';
COMMENT ON COLUMN sys_oss_config.bucket_name IS '桶名称';
COMMENT ON COLUMN sys_oss_config.prefix IS '前缀';
COMMENT ON COLUMN sys_oss_config.endpoint IS '访问站点';
COMMENT ON COLUMN sys_oss_config.domain IS '自定义域名';
COMMENT ON COLUMN sys_oss_config.is_https IS '是否https（Y=是,N=否）';
COMMENT ON COLUMN sys_oss_config.region IS '域';
COMMENT ON COLUMN sys_oss_config.access_policy IS '桶权限类型(0=private 1=public 2=custom)';
COMMENT ON COLUMN sys_oss_config.status IS '是否默认（0=是,1=否）';
COMMENT ON COLUMN sys_oss_config.ext1 IS '扩展字段';
COMMENT ON COLUMN sys_oss_config.create_dept IS '创建部门';
COMMENT ON COLUMN sys_oss_config.create_by IS '创建者';
COMMENT ON COLUMN sys_oss_config.create_time IS '创建时间';
COMMENT ON COLUMN sys_oss_config.update_by IS '更新者';
COMMENT ON COLUMN sys_oss_config.update_time IS '更新时间';
COMMENT ON COLUMN sys_oss_config.remark IS '备注';

-- 初始化-sys_oss_config 数据
INSERT INTO sys_oss_config (oss_config_id, config_key, access_key, secret_key, bucket_name, prefix, endpoint, domain, is_https, region, access_policy, status, ext1, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (1, 'minio', 'axdxa', 'axdxa123', 'axdxa', '', '127.0.0.1:9000', '', 'N', '', '1', '0', '', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17', NULL);

INSERT INTO sys_oss_config (oss_config_id, config_key, access_key, secret_key, bucket_name, prefix, endpoint, domain, is_https, region, access_policy, status, ext1, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (2, 'qiniu', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'axdxa', '', 's3-cn-north-1.qiniucs.com', '', 'N', '', '1', '1', '', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17', NULL);

INSERT INTO sys_oss_config (oss_config_id, config_key, access_key, secret_key, bucket_name, prefix, endpoint, domain, is_https, region, access_policy, status, ext1, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (3, 'aliyun', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'axdxa', '', 'oss-cn-beijing.aliyuncs.com', '', 'N', '', '1', '1', '', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17', NULL);

INSERT INTO sys_oss_config (oss_config_id, config_key, access_key, secret_key, bucket_name, prefix, endpoint, domain, is_https, region, access_policy, status, ext1, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (4, 'qcloud', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'axdxa-1240000000', '', 'cos.ap-beijing.myqcloud.com', '', 'N', 'ap-beijing', '1', '1', '', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17', NULL);

INSERT INTO sys_oss_config (oss_config_id, config_key, access_key, secret_key, bucket_name, prefix, endpoint, domain, is_https, region, access_policy, status, ext1, create_dept, create_by, create_time, update_by, update_time, remark) VALUES (5, 'image', 'axdxa', 'axdxa123', 'axdxa', 'image', '127.0.0.1:9000', '', 'N', '', '1', '1', '', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17', NULL);

-- ----------------------------
-- 21、sys_client（系统授权表）
-- ----------------------------
CREATE TABLE sys_client (
    id               bigint         NOT NULL,
    client_id        varchar(64),
    client_key       varchar(32),
    client_secret    varchar(255),
    grant_type       varchar(255),
    device_type      varchar(32),
    active_timeout   integer        DEFAULT 1800,
    timeout          integer        DEFAULT 604800,
    status           char(1)        DEFAULT '0',
    del_flag         char(1)        DEFAULT '0',
    create_dept      bigint,
    create_by        bigint,
    create_time      timestamp,
    update_by        bigint,
    update_time      timestamp,
    CONSTRAINT pk_sys_client PRIMARY KEY (id)
);

COMMENT ON TABLE sys_client IS '系统授权表';
COMMENT ON COLUMN sys_client.id IS 'id';
COMMENT ON COLUMN sys_client.client_id IS '客户端id';
COMMENT ON COLUMN sys_client.client_key IS '客户端key';
COMMENT ON COLUMN sys_client.client_secret IS '客户端秘钥';
COMMENT ON COLUMN sys_client.grant_type IS '授权类型';
COMMENT ON COLUMN sys_client.device_type IS '设备类型';
COMMENT ON COLUMN sys_client.active_timeout IS 'token活跃超时时间';
COMMENT ON COLUMN sys_client.timeout IS 'token固定超时';
COMMENT ON COLUMN sys_client.status IS '状态（0正常 1停用）';
COMMENT ON COLUMN sys_client.del_flag IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN sys_client.create_dept IS '创建部门';
COMMENT ON COLUMN sys_client.create_by IS '创建者';
COMMENT ON COLUMN sys_client.create_time IS '创建时间';
COMMENT ON COLUMN sys_client.update_by IS '更新者';
COMMENT ON COLUMN sys_client.update_time IS '更新时间';

-- 初始化-sys_client 数据
INSERT INTO sys_client (id, client_id, client_key, client_secret, grant_type, device_type, active_timeout, timeout, status, del_flag, create_dept, create_by, create_time, update_by, update_time) VALUES (1, 'e5cd7e4891bf95d1d19206ce24a7b32e', 'pc', 'pc123', 'password,social', 'pc', 1800, 604800, '0', '0', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17');

INSERT INTO sys_client (id, client_id, client_key, client_secret, grant_type, device_type, active_timeout, timeout, status, del_flag, create_dept, create_by, create_time, update_by, update_time) VALUES (2, '428a8310cd442757ae699df5d894f051', 'app', 'app123', 'password,sms,social', 'android', 1800, 604800, '0', '0', 100, 1, '2026-08-12 11:31:17', 1, '2026-08-12 11:31:17');

-- ----------------------------
-- 22、biz_flow_definition（流程定义表）
-- ----------------------------
CREATE TABLE biz_flow_definition (
    definition_id   bigint         NOT NULL,
    flow_name       varchar(100)   NOT NULL,
    flow_key        varchar(100)   NOT NULL,
    status          char(1)        DEFAULT '0',
    version         integer        DEFAULT 1,
    remark          varchar(500),
    create_dept     bigint,
    create_by       bigint,
    create_time     timestamp,
    update_by       bigint,
    update_time     timestamp,
    del_flag        char(1)        DEFAULT '0',
    CONSTRAINT pk_biz_flow_definition PRIMARY KEY (definition_id)
);

COMMENT ON TABLE biz_flow_definition IS '流程定义表';
COMMENT ON COLUMN biz_flow_definition.definition_id IS '流程定义ID';
COMMENT ON COLUMN biz_flow_definition.flow_name IS '流程名称';
COMMENT ON COLUMN biz_flow_definition.flow_key IS '流程标识（业务引用，如 leave/expense）';
COMMENT ON COLUMN biz_flow_definition.status IS '状态（0启用 1停用）';
COMMENT ON COLUMN biz_flow_definition.version IS '版本号';
COMMENT ON COLUMN biz_flow_definition.remark IS '备注';
COMMENT ON COLUMN biz_flow_definition.create_dept IS '创建部门';
COMMENT ON COLUMN biz_flow_definition.create_by IS '创建者';
COMMENT ON COLUMN biz_flow_definition.create_time IS '创建时间';
COMMENT ON COLUMN biz_flow_definition.update_by IS '更新者';
COMMENT ON COLUMN biz_flow_definition.update_time IS '更新时间';
COMMENT ON COLUMN biz_flow_definition.del_flag IS '删除标志（0代表存在 1代表删除）';

CREATE INDEX idx_flow_key ON biz_flow_definition (flow_key);

-- ----------------------------
-- 23、biz_flow_node（流程节点表）
-- ----------------------------
CREATE TABLE biz_flow_node (
    node_id           bigint          NOT NULL,
    definition_id     bigint          NOT NULL,
    node_name         varchar(100)    NOT NULL,
    node_type         char(1)         NOT NULL,
    node_sort         integer         DEFAULT 0,
    approver_type     varchar(20)     DEFAULT '',
    approver_config   varchar(1000)   DEFAULT '',
    approve_mode      varchar(20)     DEFAULT 'single',
    pick_assignee     char(1)         NOT NULL DEFAULT '0',
    condition_expr    varchar(500)    DEFAULT '',
    remark            varchar(500),
    create_dept       bigint,
    create_by         bigint,
    create_time       timestamp,
    update_by         bigint,
    update_time       timestamp,
    del_flag          char(1)         DEFAULT '0',
    CONSTRAINT pk_biz_flow_node PRIMARY KEY (node_id)
);

COMMENT ON TABLE biz_flow_node IS '流程节点表';
COMMENT ON COLUMN biz_flow_node.node_id IS '节点ID';
COMMENT ON COLUMN biz_flow_node.definition_id IS '流程定义ID';
COMMENT ON COLUMN biz_flow_node.node_name IS '节点名称';
COMMENT ON COLUMN biz_flow_node.node_type IS '节点类型（0开始 1审批 2结束）';
COMMENT ON COLUMN biz_flow_node.node_sort IS '节点排序（决定流转顺序）';
COMMENT ON COLUMN biz_flow_node.approver_type IS '审批人类型（user指定成员 role指定角色 expr表达式）';
COMMENT ON COLUMN biz_flow_node.approver_config IS '审批人配置（user/role存ID集合JSON，expr存#类名.方法名(参数)表达式）';
COMMENT ON COLUMN biz_flow_node.approve_mode IS '审批方式（single单人 all会签 any或签）';
COMMENT ON COLUMN biz_flow_node.pick_assignee IS '是否由上一审批人指定审批人（0否 1是；为 1 时审批人配置作为候选范围）';
COMMENT ON COLUMN biz_flow_node.condition_expr IS '条件表达式（支持${}与SpringEL，发起及审批后按条件动态重建链路，不满足的节点删除，为空表示总是参与）';
COMMENT ON COLUMN biz_flow_node.remark IS '备注';
COMMENT ON COLUMN biz_flow_node.create_dept IS '创建部门';
COMMENT ON COLUMN biz_flow_node.create_by IS '创建者';
COMMENT ON COLUMN biz_flow_node.create_time IS '创建时间';
COMMENT ON COLUMN biz_flow_node.update_by IS '更新者';
COMMENT ON COLUMN biz_flow_node.update_time IS '更新时间';
COMMENT ON COLUMN biz_flow_node.del_flag IS '删除标志（0代表存在 1代表删除）';

CREATE INDEX idx_biz_flow_node_definition ON biz_flow_node (definition_id);

-- ----------------------------
-- 24、biz_flow_instance（流程实例表）
-- ----------------------------
CREATE TABLE biz_flow_instance (
    instance_id        bigint         NOT NULL,
    definition_id      bigint         NOT NULL,
    business_type      varchar(50)    DEFAULT '',
    business_id        varchar(64)    DEFAULT '',
    title              varchar(200)   DEFAULT '',
    initiator_id       bigint         NOT NULL,
    status             char(1)        DEFAULT '0',
    current_node_ids   varchar(500)   DEFAULT '',
    variables          text,
    start_time         timestamp,
    end_time           timestamp,
    create_dept        bigint,
    create_by          bigint,
    create_time        timestamp,
    update_by          bigint,
    update_time        timestamp,
    del_flag           char(1)        DEFAULT '0',
    CONSTRAINT pk_biz_flow_instance PRIMARY KEY (instance_id),
    CONSTRAINT uk_business UNIQUE (business_type, business_id)
);

COMMENT ON TABLE biz_flow_instance IS '流程实例表';
COMMENT ON COLUMN biz_flow_instance.instance_id IS '流程实例ID';
COMMENT ON COLUMN biz_flow_instance.definition_id IS '流程定义ID';
COMMENT ON COLUMN biz_flow_instance.business_type IS '业务类型';
COMMENT ON COLUMN biz_flow_instance.business_id IS '业务主键ID';
COMMENT ON COLUMN biz_flow_instance.title IS '流程标题';
COMMENT ON COLUMN biz_flow_instance.initiator_id IS '发起人ID';
COMMENT ON COLUMN biz_flow_instance.status IS '状态（0进行中 1已通过 2已驳回 3已撤销）';
COMMENT ON COLUMN biz_flow_instance.current_node_ids IS '当前节点ID集合（逗号分隔，支持并行）';
COMMENT ON COLUMN biz_flow_instance.variables IS '流程变量（JSON，条件表达式求值使用）';
COMMENT ON COLUMN biz_flow_instance.start_time IS '发起时间';
COMMENT ON COLUMN biz_flow_instance.end_time IS '结束时间';
COMMENT ON COLUMN biz_flow_instance.create_dept IS '创建部门';
COMMENT ON COLUMN biz_flow_instance.create_by IS '创建者';
COMMENT ON COLUMN biz_flow_instance.create_time IS '创建时间';
COMMENT ON COLUMN biz_flow_instance.update_by IS '更新者';
COMMENT ON COLUMN biz_flow_instance.update_time IS '更新时间';
COMMENT ON COLUMN biz_flow_instance.del_flag IS '删除标志（0代表存在 1代表删除）';

CREATE INDEX idx_biz_flow_instance_definition ON biz_flow_instance (definition_id);
CREATE INDEX idx_initiator ON biz_flow_instance (initiator_id, business_type);
CREATE INDEX idx_status ON biz_flow_instance (status);

-- ----------------------------
-- 25、biz_flow_task（流程任务表（实例节点，承载待办/已办/审批链路））
-- ----------------------------
CREATE TABLE biz_flow_task (
    task_id                bigint          NOT NULL,
    instance_id            bigint          NOT NULL,
    node_id                bigint          NOT NULL,
    node_sort              integer         DEFAULT 0,
    assignee_id            bigint,
    candidate_ids          varchar(500)    DEFAULT '',
    original_assignee_id   bigint,
    parent_task_id         bigint,
    status                 char(1)         DEFAULT '0',
    comment_content        varchar(1000)   DEFAULT '',
    assign_time            timestamp,
    handle_time            timestamp,
    create_dept            bigint,
    create_by              bigint,
    create_time            timestamp,
    update_by              bigint,
    update_time            timestamp,
    del_flag               char(1)         DEFAULT '0',
    CONSTRAINT pk_biz_flow_task PRIMARY KEY (task_id)
);

COMMENT ON TABLE biz_flow_task IS '流程任务表（实例节点，承载待办/已办/审批链路）';
COMMENT ON COLUMN biz_flow_task.task_id IS '任务ID';
COMMENT ON COLUMN biz_flow_task.instance_id IS '流程实例ID';
COMMENT ON COLUMN biz_flow_task.node_id IS '节点ID';
COMMENT ON COLUMN biz_flow_task.node_sort IS '节点排序（冗余，按此展示链路）';
COMMENT ON COLUMN biz_flow_task.assignee_id IS '当前处理人ID';
COMMENT ON COLUMN biz_flow_task.candidate_ids IS '候选处理人ID集合（逗号分隔，或签/待认领）';
COMMENT ON COLUMN biz_flow_task.original_assignee_id IS '原处理人ID（转办记录）';
COMMENT ON COLUMN biz_flow_task.parent_task_id IS '父任务ID（驳回回溯/会签子任务/转办链路）';
COMMENT ON COLUMN biz_flow_task.status IS '状态（0待办 1已通过 2已驳回 3已转办 4已撤销 5未到达 6已跳过）';
COMMENT ON COLUMN biz_flow_task.comment_content IS '审批意见';
COMMENT ON COLUMN biz_flow_task.assign_time IS '指派时间';
COMMENT ON COLUMN biz_flow_task.handle_time IS '处理时间';
COMMENT ON COLUMN biz_flow_task.create_dept IS '创建部门';
COMMENT ON COLUMN biz_flow_task.create_by IS '创建者';
COMMENT ON COLUMN biz_flow_task.create_time IS '创建时间';
COMMENT ON COLUMN biz_flow_task.update_by IS '更新者';
COMMENT ON COLUMN biz_flow_task.update_time IS '更新时间';
COMMENT ON COLUMN biz_flow_task.del_flag IS '删除标志（0代表存在 1代表删除）';

CREATE INDEX idx_biz_flow_task_instance ON biz_flow_task (instance_id);
CREATE INDEX idx_assignee_status ON biz_flow_task (assignee_id, status);
CREATE INDEX idx_parent ON biz_flow_task (parent_task_id);

-- ----------------------------
-- 26、biz_flow_task_ext（审批任务拓展表（审批时上传的图片/附件等拓展数据））
-- ----------------------------
CREATE TABLE biz_flow_task_ext (
    ext_id        bigint         NOT NULL,
    task_id       bigint         NOT NULL,
    field_name    varchar(64)    NOT NULL,
    field_value   text,
    field_type    varchar(20)    DEFAULT 'text',
    remark        varchar(500),
    create_dept   bigint,
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    del_flag      char(1)        DEFAULT '0',
    CONSTRAINT pk_biz_flow_task_ext PRIMARY KEY (ext_id)
);

COMMENT ON TABLE biz_flow_task_ext IS '审批任务拓展表（审批时上传的图片/附件等拓展数据）';
COMMENT ON COLUMN biz_flow_task_ext.ext_id IS '拓展ID';
COMMENT ON COLUMN biz_flow_task_ext.task_id IS '审批任务ID';
COMMENT ON COLUMN biz_flow_task_ext.field_name IS '拓展字段名（如 image/attachment/customField）';
COMMENT ON COLUMN biz_flow_task_ext.field_value IS '拓展字段值（图片/附件URL或JSON）';
COMMENT ON COLUMN biz_flow_task_ext.field_type IS '字段类型（text文本 image图片 file附件 json对象）';
COMMENT ON COLUMN biz_flow_task_ext.remark IS '备注';
COMMENT ON COLUMN biz_flow_task_ext.create_dept IS '创建部门';
COMMENT ON COLUMN biz_flow_task_ext.create_by IS '创建者';
COMMENT ON COLUMN biz_flow_task_ext.create_time IS '创建时间';
COMMENT ON COLUMN biz_flow_task_ext.update_by IS '更新者';
COMMENT ON COLUMN biz_flow_task_ext.update_time IS '更新时间';
COMMENT ON COLUMN biz_flow_task_ext.del_flag IS '删除标志（0代表存在 1代表删除）';

CREATE INDEX idx_task ON biz_flow_task_ext (task_id);

-- ----------------------------
-- 27、biz_flow_history（流程历史表）
-- ----------------------------
CREATE TABLE biz_flow_history (
    history_id        bigint          NOT NULL,
    instance_id       bigint          NOT NULL,
    task_id           bigint,
    node_id           bigint,
    node_name         varchar(100)    DEFAULT '',
    operator_id       bigint,
    action            varchar(20)     NOT NULL,
    from_node_id      bigint,
    to_node_id        bigint,
    comment_content   varchar(1000)   DEFAULT '',
    create_dept       bigint,
    create_by         bigint,
    create_time       timestamp,
    update_by         bigint,
    update_time       timestamp,
    del_flag          char(1)         DEFAULT '0',
    CONSTRAINT pk_biz_flow_history PRIMARY KEY (history_id)
);

COMMENT ON TABLE biz_flow_history IS '流程历史表';
COMMENT ON COLUMN biz_flow_history.history_id IS '历史ID';
COMMENT ON COLUMN biz_flow_history.instance_id IS '流程实例ID';
COMMENT ON COLUMN biz_flow_history.task_id IS '任务ID';
COMMENT ON COLUMN biz_flow_history.node_id IS '节点ID';
COMMENT ON COLUMN biz_flow_history.node_name IS '节点名称（快照）';
COMMENT ON COLUMN biz_flow_history.operator_id IS '操作人ID';
COMMENT ON COLUMN biz_flow_history.action IS '操作类型（submit发起 approve通过 reject驳回 transfer转办 cancel撤销）';
COMMENT ON COLUMN biz_flow_history.from_node_id IS '来源节点ID';
COMMENT ON COLUMN biz_flow_history.to_node_id IS '目标节点ID';
COMMENT ON COLUMN biz_flow_history.comment_content IS '操作意见';
COMMENT ON COLUMN biz_flow_history.create_dept IS '创建部门';
COMMENT ON COLUMN biz_flow_history.create_by IS '创建者';
COMMENT ON COLUMN biz_flow_history.create_time IS '创建时间';
COMMENT ON COLUMN biz_flow_history.update_by IS '更新者';
COMMENT ON COLUMN biz_flow_history.update_time IS '更新时间';
COMMENT ON COLUMN biz_flow_history.del_flag IS '删除标志（0代表存在 1代表删除）';

CREATE INDEX idx_biz_flow_history_instance ON biz_flow_history (instance_id);
CREATE INDEX idx_operator ON biz_flow_history (operator_id, action);
CREATE INDEX idx_action ON biz_flow_history (action);

-- ----------------------------
-- 28、biz_flow_item_decision（流程条目判定表（一行 = 某任务对某业务条目的一次同意/驳回））
-- ----------------------------
CREATE TABLE biz_flow_item_decision (
    decision_id    bigint         NOT NULL,
    task_id        bigint         NOT NULL,
    item_id        bigint         NOT NULL,
    node_id        bigint         NOT NULL,
    node_name      varchar(100)   DEFAULT '',
    node_sort      bigint         NOT NULL,
    agree_flag     char(1)        NOT NULL,
    audit_remark   varchar(500),
    create_dept    bigint,
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_biz_flow_item_decision PRIMARY KEY (decision_id),
    CONSTRAINT uk_task_item UNIQUE (task_id, item_id)
);

COMMENT ON TABLE biz_flow_item_decision IS '流程条目判定表（一行 = 某任务对某业务条目的一次同意/驳回）';
COMMENT ON COLUMN biz_flow_item_decision.decision_id IS '判定记录ID';
COMMENT ON COLUMN biz_flow_item_decision.task_id IS '流程任务ID（biz_flow_task.task_id）';
COMMENT ON COLUMN biz_flow_item_decision.item_id IS '业务条目ID（业务侧主键）';
COMMENT ON COLUMN biz_flow_item_decision.node_id IS '审批节点ID（biz_flow_node.node_id）';
COMMENT ON COLUMN biz_flow_item_decision.node_name IS '节点名称（快照）';
COMMENT ON COLUMN biz_flow_item_decision.node_sort IS '节点排序（快照，判定上级节点是否已驳回用）';
COMMENT ON COLUMN biz_flow_item_decision.agree_flag IS '是否同意（Y同意 N驳回，字典 sys_yes_no）';
COMMENT ON COLUMN biz_flow_item_decision.audit_remark IS '审批意见';
COMMENT ON COLUMN biz_flow_item_decision.create_dept IS '创建部门';
COMMENT ON COLUMN biz_flow_item_decision.create_by IS '创建者';
COMMENT ON COLUMN biz_flow_item_decision.create_time IS '创建时间';
COMMENT ON COLUMN biz_flow_item_decision.update_by IS '更新者';
COMMENT ON COLUMN biz_flow_item_decision.update_time IS '更新时间';

CREATE INDEX idx_item ON biz_flow_item_decision (item_id);

-- ----------------------------
-- 29、sys_message（消息表（站内信，业务/流程消息通知））
-- ----------------------------
CREATE TABLE sys_message (
    message_id        bigint         NOT NULL,
    receive_user_id   bigint         NOT NULL,
    title             varchar(200)   NOT NULL,
    content           text,
    message_type      char(1)        DEFAULT '1',
    business_type     char(1)        DEFAULT '1',
    business_id       varchar(64)    DEFAULT '',
    flow_task_id      bigint,
    pc_url            varchar(255)   DEFAULT '',
    app_url           varchar(255)   DEFAULT '',
    read_flag         char(1)        DEFAULT '0',
    read_time         timestamp,
    create_dept       bigint,
    create_by         bigint,
    create_time       timestamp,
    update_by         bigint,
    update_time       timestamp,
    del_flag          char(1)        DEFAULT '0',
    CONSTRAINT pk_sys_message PRIMARY KEY (message_id)
);

COMMENT ON TABLE sys_message IS '消息表（站内信，业务/流程消息通知）';
COMMENT ON COLUMN sys_message.message_id IS '消息ID';
COMMENT ON COLUMN sys_message.receive_user_id IS '接收人ID';
COMMENT ON COLUMN sys_message.title IS '消息标题';
COMMENT ON COLUMN sys_message.content IS '消息内容';
COMMENT ON COLUMN sys_message.message_type IS '消息类型（1业务 2流程）';
COMMENT ON COLUMN sys_message.business_type IS '业务类型（1承包商管理 2隐患排查）';
COMMENT ON COLUMN sys_message.business_id IS '业务ID（关联具体业务记录主键，与 biz_flow_instance.business_id 对齐）';
COMMENT ON COLUMN sys_message.flow_task_id IS '流程任务ID（关联 biz_flow_task.task_id，仅流程类消息）';
COMMENT ON COLUMN sys_message.pc_url IS 'PC端跳转地址';
COMMENT ON COLUMN sys_message.app_url IS 'APP端跳转地址';
COMMENT ON COLUMN sys_message.read_flag IS '是否已读（0未读 1已读）';
COMMENT ON COLUMN sys_message.read_time IS '阅读时间';
COMMENT ON COLUMN sys_message.create_dept IS '创建部门';
COMMENT ON COLUMN sys_message.create_by IS '创建者';
COMMENT ON COLUMN sys_message.create_time IS '创建时间';
COMMENT ON COLUMN sys_message.update_by IS '更新者';
COMMENT ON COLUMN sys_message.update_time IS '更新时间';
COMMENT ON COLUMN sys_message.del_flag IS '删除标志（0代表存在 1代表删除）';

CREATE INDEX idx_receive_user ON sys_message (receive_user_id, read_flag);
CREATE INDEX idx_message_type ON sys_message (message_type);
CREATE INDEX idx_business ON sys_message (business_type, business_id);
CREATE INDEX idx_flow_task ON sys_message (flow_task_id);

-- ----------------------------
-- 30、sys_quick_entry（常用功能条目表）
-- ----------------------------
CREATE TABLE sys_quick_entry (
    entry_id      bigint         NOT NULL,
    entry_name    varchar(50)    NOT NULL,
    icon          bigint,
    path          varchar(255)   NOT NULL,
    app_path      varchar(255),
    link_type     char(1)        DEFAULT '0',
    perms         varchar(100),
    is_default    char(1)        DEFAULT 'N',
    order_num     integer        DEFAULT 0,
    status        char(1)        DEFAULT '0',
    create_dept   bigint,
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    remark        varchar(500),
    del_flag      char(1)        DEFAULT '0',
    CONSTRAINT pk_sys_quick_entry PRIMARY KEY (entry_id)
);

COMMENT ON TABLE sys_quick_entry IS '常用功能条目表';
COMMENT ON COLUMN sys_quick_entry.entry_id IS '条目ID';
COMMENT ON COLUMN sys_quick_entry.entry_name IS '条目名称';
COMMENT ON COLUMN sys_quick_entry.icon IS '图标（OSS ID，关联 sys_oss.oss_id）';
COMMENT ON COLUMN sys_quick_entry.path IS '跳转地址（站内路由路径或外链URL）';
COMMENT ON COLUMN sys_quick_entry.app_path IS '移动端路由（App 内跳转路径，选填）';
COMMENT ON COLUMN sys_quick_entry.link_type IS '跳转类型（0站内路由 1外链）';
COMMENT ON COLUMN sys_quick_entry.perms IS '所需权限标识（为空则仅按路由可达性判断）';
COMMENT ON COLUMN sys_quick_entry.is_default IS '是否默认展示（Y是 N否）';
COMMENT ON COLUMN sys_quick_entry.order_num IS '显示顺序';
COMMENT ON COLUMN sys_quick_entry.status IS '状态（0正常 1停用）';
COMMENT ON COLUMN sys_quick_entry.create_dept IS '创建部门';
COMMENT ON COLUMN sys_quick_entry.create_by IS '创建者';
COMMENT ON COLUMN sys_quick_entry.create_time IS '创建时间';
COMMENT ON COLUMN sys_quick_entry.update_by IS '更新者';
COMMENT ON COLUMN sys_quick_entry.update_time IS '更新时间';
COMMENT ON COLUMN sys_quick_entry.remark IS '备注';
COMMENT ON COLUMN sys_quick_entry.del_flag IS '删除标志（0代表存在 1代表删除）';

CREATE INDEX idx_status_default ON sys_quick_entry (status, is_default);

-- 初始化-sys_quick_entry 数据
INSERT INTO sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) VALUES (2, '我的待办', NULL, '/flow/flowTodo', '0', NULL, 'Y', 2, '0', 100, 1, '2026-09-13 17:00:00', NULL, NULL, '该菜单无权限标识，仅按路由可达性判断', '0');

INSERT INTO sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) VALUES (3, '我的已办', NULL, '/flow/flowDone', '0', NULL, 'Y', 3, '0', 100, 1, '2026-09-13 17:00:00', NULL, NULL, '该菜单无权限标识，仅按路由可达性判断', '0');

INSERT INTO sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) VALUES (4, '我的发起', NULL, '/flow/flowInitiated', '0', NULL, 'Y', 4, '0', 100, 1, '2026-09-13 17:00:00', NULL, NULL, '该菜单无权限标识，仅按路由可达性判断', '0');

INSERT INTO sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) VALUES (5, '用户管理', NULL, '/system/user', '0', 'system:user:list', 'Y', 5, '0', 100, 1, '2026-09-13 17:00:00', NULL, NULL, '', '0');

INSERT INTO sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) VALUES (6, '部门管理', NULL, '/system/dept', '0', 'system:dept:list', 'Y', 6, '0', 100, 1, '2026-09-13 17:00:00', NULL, NULL, '', '0');

INSERT INTO sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) VALUES (7, '角色管理', NULL, '/system/role', '0', 'system:role:list', 'Y', 7, '0', 100, 1, '2026-09-13 17:00:00', NULL, NULL, '', '0');

INSERT INTO sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) VALUES (8, '菜单管理', NULL, '/system/menu', '0', 'system:menu:list', 'Y', 8, '0', 100, 1, '2026-09-13 17:00:00', NULL, NULL, '', '0');

INSERT INTO sys_quick_entry (entry_id, entry_name, icon, path, link_type, perms, is_default, order_num, status, create_dept, create_by, create_time, update_by, update_time, remark, del_flag) VALUES (9, '字典管理', NULL, '/system/dict', '0', 'system:dict:list', 'Y', 9, '0', 100, 1, '2026-09-13 17:00:00', NULL, NULL, '', '0');

-- ----------------------------
-- 31、sys_user_quick_entry（用户常用功能个性化表）
-- ----------------------------
CREATE TABLE sys_user_quick_entry (
    id            bigint      NOT NULL,
    user_id       bigint      NOT NULL,
    entry_id      bigint      NOT NULL,
    visible       char(1)     DEFAULT '1',
    order_num     integer     DEFAULT 0,
    create_dept   bigint,
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_sys_user_quick_entry PRIMARY KEY (id),
    CONSTRAINT uk_user_entry UNIQUE (user_id, entry_id)
);

COMMENT ON TABLE sys_user_quick_entry IS '用户常用功能个性化表';
COMMENT ON COLUMN sys_user_quick_entry.id IS '主键ID';
COMMENT ON COLUMN sys_user_quick_entry.user_id IS '用户ID（关联 sys_user.user_id）';
COMMENT ON COLUMN sys_user_quick_entry.entry_id IS '条目ID（关联 sys_quick_entry.entry_id）';
COMMENT ON COLUMN sys_user_quick_entry.visible IS '是否展示（0隐藏 1展示）';
COMMENT ON COLUMN sys_user_quick_entry.order_num IS '用户自定义排序';
COMMENT ON COLUMN sys_user_quick_entry.create_dept IS '创建部门';
COMMENT ON COLUMN sys_user_quick_entry.create_by IS '创建者';
COMMENT ON COLUMN sys_user_quick_entry.create_time IS '创建时间';
COMMENT ON COLUMN sys_user_quick_entry.update_by IS '更新者';
COMMENT ON COLUMN sys_user_quick_entry.update_time IS '更新时间';

-- ----------------------------
-- 32、sys_config_tree（多级配置表（配置树））
-- ----------------------------
CREATE TABLE sys_config_tree (
    id             bigint         NOT NULL,
    parent_id      bigint         DEFAULT 0,
    ancestors      varchar(500)   DEFAULT '',
    name           varchar(100)   NOT NULL,
    config_type    varchar(50)    NOT NULL,
    config_key     varchar(100),
    config_value   varchar(500),
    order_num      integer        DEFAULT 0,
    del_flag       char(1)        DEFAULT '0',
    create_dept    bigint,
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    remark         varchar(500),
    CONSTRAINT pk_sys_config_tree PRIMARY KEY (id),
    CONSTRAINT uk_config_key UNIQUE (config_key)
);

COMMENT ON TABLE sys_config_tree IS '多级配置表（配置树）';
COMMENT ON COLUMN sys_config_tree.id IS '主键ID';
COMMENT ON COLUMN sys_config_tree.parent_id IS '父节点ID（顶层为 0）';
COMMENT ON COLUMN sys_config_tree.ancestors IS '祖级列表（逗号分隔，如 0,100,101）';
COMMENT ON COLUMN sys_config_tree.name IS '配置名称';
COMMENT ON COLUMN sys_config_tree.config_type IS '配置类型（配置域，同一 config_type 构成一棵树）';
COMMENT ON COLUMN sys_config_tree.config_key IS '配置键（可为空；全局唯一，业务按配置键引用本节点）';
COMMENT ON COLUMN sys_config_tree.config_value IS '配置值';
COMMENT ON COLUMN sys_config_tree.order_num IS '同级显示顺序';
COMMENT ON COLUMN sys_config_tree.del_flag IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN sys_config_tree.create_dept IS '创建部门';
COMMENT ON COLUMN sys_config_tree.create_by IS '创建者';
COMMENT ON COLUMN sys_config_tree.create_time IS '创建时间';
COMMENT ON COLUMN sys_config_tree.update_by IS '更新者';
COMMENT ON COLUMN sys_config_tree.update_time IS '更新时间';
COMMENT ON COLUMN sys_config_tree.remark IS '备注';

CREATE INDEX idx_sys_config_tree_parent_id ON sys_config_tree (parent_id);
CREATE INDEX idx_config_type ON sys_config_tree (config_type);

-- 管理员角色（role_id=2）默认拥有全部菜单（角色菜单关系由下方 SELECT 批量写入）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 2, menu_id from sys_menu;

COMMIT;
