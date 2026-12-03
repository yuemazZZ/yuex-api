-- =============================================================================
-- 增量脚本：清理死菜单 + 新增内置默认角色（管理员 / 散户）
-- 创建时间：2026-12-03 14:50:00
-- 适用库：yuex-vue（在基线 V3 全量脚本基础上执行的存量库）
-- 说明：
--   1) 删除 5 个「后端无对应接口、前端也未使用」的死按钮菜单：
--      1040 操作查询(monitor:operlog:query)、1043 登录查询(monitor:logininfor:query)、
--      1046 在线查询(monitor:online:query)、1047 批量强退(monitor:online:batchLogout)、
--      1600 文件查询(system:oss:query)
--      查询能力走后端 list 接口的列表条件；在线用户只有单条强退接口，无批量强退。
--   2) 删除 132「字典数据」隐藏路由：其 component(system/dict/data) 在前端已并入
--      system/dict/index.vue（字典管理单页），该路由指向不存在的页面。
--      保留 1601 文件上传 / 1603 文件删除：前端文件管理页用它们控制按钮显隐；
--      上传/删除接口按业务表单需要仅要求登录，菜单按钮只用于前端控制按钮显隐。
--   3) 新增内置默认角色（role_id 紧随全量安装脚本现有最大值递增）：
--      role_id=2 管理员 role_key=admin    ：拥有全部菜单权限（菜单增删改仍仅超级管理员可操作）
--      role_id=3 散户   role_key=app_user ：用户端注册自动授予，不分配菜单
--      角色 key 常量见 SystemConstants.ADMIN_ROLE_KEY / APP_USER_ROLE_KEY；
--      散户默认角色分配逻辑见 SysUserServiceImpl#registerUser。
--   4) 多级配置（sys_config_tree）：菜单保留不删；清空配置数据与配置域字典（本模板不启用配置域）。
--   5) 业务类型字典清空数据：业务类型枚举（BizBusinessType / FlowBusinessType）清空枚举值、保留字段骨架，
--      字典类型保留、仅清空字典数据，接入业务时再补枚举值与字典数据（ExtFieldType 属流程通用能力，枚举值与字典都保留）。
--   6) 多级配置增加配置键 config_key（可为空、全局唯一），业务改按配置键引用配置节点（翻译 key→名称）。
-- 执行顺序：script/sql/ 下按字典序执行；本脚本为一次性增量，重复执行会因主键冲突报错。
-- =============================================================================

-- 1) 清理死按钮菜单（先删角色关联，再删菜单本身）
delete from sys_role_menu where menu_id in (1040, 1043, 1046, 1047, 1600);
delete from sys_menu where menu_id in (1040, 1043, 1046, 1047, 1600);

-- 2) 清理指向不存在前端页面的隐藏路由「字典数据」
delete from sys_role_menu where menu_id = 132;
delete from sys_menu where menu_id = 132;

-- 3) 新增内置默认角色
insert into sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_dept, create_by, create_time, update_by, update_time, remark)
values (2, '管理员', 'admin', 2, '1', 1, 1, '0', '0', 100, 1, '2026-12-03 14:50:00', null, null, '默认管理员角色（拥有全部菜单权限，菜单增删改仍仅超级管理员可操作）');

insert into sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_dept, create_by, create_time, update_by, update_time, remark)
values (3, '散户', 'app_user', 3, '5', 1, 1, '0', '0', 100, 1, '2026-12-03 14:50:00', null, null, '散户默认角色（用户端注册自动授予，不分配菜单）');

-- 管理员角色：默认拥有全部菜单（超级管理员按角色判定另行放行，不依赖本表）
insert into sys_role_menu (role_id, menu_id) select 2, menu_id from sys_menu;

-- 4) 清空多级配置（sys_config_tree）：菜单保留，清空配置数据与配置域字典
delete from sys_config_tree;
delete from sys_dict_data where dict_type = 'sys_config_tree_type';
delete from sys_dict_type where dict_type = 'sys_config_tree_type';

-- 5) 清空业务类型字典数据（字典类型与枚举字段骨架保留，接入业务时再补数据）
delete from sys_dict_data where dict_type in ('biz_business_type', 'biz_flow_business_type');

-- 6) 多级配置增加配置键（可为空、全局唯一），业务按配置键引用配置节点（翻译 key→名称）
alter table sys_config_tree
    add column config_key varchar(100) default null comment '配置键（可为空；全局唯一，业务按配置键引用本节点）' after config_type,
    add unique index uk_config_key (config_key);
