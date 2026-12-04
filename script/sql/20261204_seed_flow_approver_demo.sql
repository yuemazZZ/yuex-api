-- ----------------------------
-- 演示数据：流程审批普通角色 + 请假审批测试流程（2026-12-04）
--
-- 用途：在开发/演示库中创建一套可直接登录体验的审批数据：
--   1) 角色「普通用户」：仅授予「流程管理 → 我的待办/我的已办/我的发起」+「消息通知」，不给任何 flow:* 按钮权限；
--   2) 测试账号 flowtest / Flow@123456（同 admin 的加密方式，BCrypt）；
--   3) 流程定义「请假审批」（flow_key=leave）：发起 → 直属主管审批 → 人事审批 → 结束，
--      两个审批节点都按角色「普通用户」解析审批人（可多人，单人审批先到先得）；
--   4) 两条演示实例：
--      - 管理员请假（进行中，待办在 flowtest 名下）；
--      - 流程测试员请假（已驳回，可在「我的发起」里点「重新提交」）。
--
-- ⚠️ 仅演示数据，勿在生产库执行；重复执行会覆盖同 ID 的演示数据并重建两条演示实例。
-- 执行方式：mysql -uroot -p yuex-vue < 20261204_seed_flow_approver_demo.sql
-- 执行后若前端字典缓存未刷新，在「系统管理 → 字典管理」点刷新缓存，或删除 Redis key `sys_dict`。
-- ----------------------------

-- 1. 演示角色（data_scope=5 仅本人数据权限；无 flow:* 权限点，靠菜单授权）
INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_dept, create_by, create_time, remark)
VALUES (2100000000000000101, '普通用户', 'normal_user', 10, '5', 1, 1, '0', '0', 100, 1, NOW(),
        '演示角色：仅流程待办/已办/发起菜单，不具备流程定义、实例管理权限')
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), role_key = VALUES(role_key), status = '0', del_flag = '0', remark = VALUES(remark);

-- 2. 演示账号 flowtest / Flow@123456（密码为 BCrypt 哈希）
INSERT INTO sys_user (user_id, dept_id, user_name, nick_name, user_type, email, phonenumber, sex, password, status, del_flag, login_ip, create_dept, create_by, create_time, remark)
VALUES (2100000000000000102, 100, 'flowtest', '流程测试员', 'sys_user', '', '', '2',
        '$2a$10$ujUoE0WOKMoeO7NPuAyGLuU4jbpkG3ILN1usWdalCZYsPPhxv37ma', '0', '0', '', 100, 1, NOW(),
        '演示账号：普通用户角色，初始密码 Flow@123456')
ON DUPLICATE KEY UPDATE nick_name = VALUES(nick_name), user_type = 'sys_user', password = VALUES(password), status = '0', del_flag = '0', remark = VALUES(remark);

-- 3. 账号-角色
INSERT IGNORE INTO sys_user_role (user_id, role_id) VALUES (2100000000000000102, 2100000000000000101);

-- 4. 角色菜单：流程管理（目录）+ 我的待办/我的已办/我的发起 + 消息通知
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES
  (2100000000000000101, 2096889215297806338), -- 流程管理
  (2100000000000000101, 2096890900000000001), -- 我的待办
  (2100000000000000101, 2096890900000000002), -- 我的已办
  (2100000000000000101, 2096890900000000003), -- 我的发起
  (2100000000000000101, 2100885775614517250); -- 消息通知

-- 5. 流程业务类型字典（前端流程列表按业务类型展示「请假审批」）
INSERT IGNORE INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, remark)
VALUES (24, '流程业务类型', 'biz_flow_business_type', 100, 1, NOW(), '流程业务类型列表');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, remark)
VALUES (2100000000000000161, 0, '请假审批', 'leave', 'biz_flow_business_type', '', 'primary', 'N', 100, 1, NOW(), '演示：请假审批')
ON DUPLICATE KEY UPDATE dict_label = VALUES(dict_label), dict_value = VALUES(dict_value), dict_type = VALUES(dict_type), remark = VALUES(remark);

-- 6. 流程定义「请假审批」
INSERT INTO biz_flow_definition (definition_id, flow_name, flow_key, status, version, remark, create_dept, create_by, create_time, del_flag)
VALUES (2100000000000000111, '请假审批', 'leave', '0', 1,
        '演示流程：发起 → 直属主管审批 → 人事审批 → 结束；审批人按角色「普通用户」解析',
        100, 1, NOW(), '0')
ON DUPLICATE KEY UPDATE flow_name = VALUES(flow_name), status = '0', version = 1, remark = VALUES(remark), del_flag = '0';

-- 6.1 节点（开始 1 / 直属主管 2 / 人事 3 / 结束 4）
INSERT INTO biz_flow_node (node_id, definition_id, node_name, node_type, node_sort, approver_type, approver_config, approve_mode, pick_assignee, condition_expr, create_dept, create_by, create_time, del_flag)
VALUES
  (2100000000000000121, 2100000000000000111, '开始', '0', 1, '', '', 'single', '0', '', 100, 1, NOW(), '0'),
  (2100000000000000122, 2100000000000000111, '直属主管审批', '1', 2, 'role', '["2100000000000000101"]', 'single', '0', '', 100, 1, NOW(), '0'),
  (2100000000000000123, 2100000000000000111, '人事审批', '1', 3, 'role', '["2100000000000000101"]', 'single', '0', '', 100, 1, NOW(), '0'),
  (2100000000000000124, 2100000000000000111, '结束', '2', 4, '', '', 'single', '0', '', 100, 1, NOW(), '0')
ON DUPLICATE KEY UPDATE node_name = VALUES(node_name), node_type = VALUES(node_type), node_sort = VALUES(node_sort),
  approver_type = VALUES(approver_type), approver_config = VALUES(approver_config), approve_mode = VALUES(approve_mode),
  pick_assignee = VALUES(pick_assignee), condition_expr = VALUES(condition_expr), del_flag = '0';

-- 7. 清理旧演示实例（按 instance_id / business_id）
DELETE FROM biz_flow_history WHERE instance_id IN (2100000000000000131, 2100000000000000132);
DELETE FROM biz_flow_task WHERE instance_id IN (2100000000000000131, 2100000000000000132);
DELETE FROM biz_flow_instance WHERE instance_id IN (2100000000000000131, 2100000000000000132)
   OR business_id IN ('LEAVE-DEMO-20261204-001', 'LEAVE-DEMO-20261204-002');

-- 8. 演示实例 A：管理员请假（进行中，直属主管待办在 flowtest 名下）
INSERT INTO biz_flow_instance (instance_id, definition_id, business_type, business_id, title, initiator_id, status, current_node_ids, variables, start_time, end_time, create_dept, create_by, create_time, del_flag)
VALUES (2100000000000000131, 2100000000000000111, 'leave', 'LEAVE-DEMO-20261204-001', '管理员请假 3 天（流程演示）', 1, '0',
        '2100000000000000122', '{"days":3,"reason":"流程演示：请假审批"}', NOW(), NULL, 100, 1, NOW(), '0');

INSERT INTO biz_flow_task (task_id, instance_id, node_id, node_sort, assignee_id, candidate_ids, status, comment_content, assign_time, handle_time, create_dept, create_by, create_time, del_flag)
VALUES
  (2100000000000000141, 2100000000000000131, 2100000000000000122, 2, 2100000000000000102, '', '0', '', NOW(), NULL, 100, 1, NOW(), '0'),
  (2100000000000000142, 2100000000000000131, 2100000000000000123, 3, 2100000000000000102, '', '5', '', NULL, NULL, 100, 1, NOW(), '0');

INSERT INTO biz_flow_history (history_id, instance_id, task_id, node_id, node_name, operator_id, action, comment_content, create_dept, create_by, create_time, del_flag)
VALUES (2100000000000000151, 2100000000000000131, NULL, NULL, '', 1, 'submit', '发起流程（演示数据）', 100, 1, NOW(), '0');

-- 9. 演示实例 B：流程测试员请假（已驳回，可在「我的发起」重新提交）
INSERT INTO biz_flow_instance (instance_id, definition_id, business_type, business_id, title, initiator_id, status, current_node_ids, variables, start_time, end_time, create_dept, create_by, create_time, del_flag)
VALUES (2100000000000000132, 2100000000000000111, 'leave', 'LEAVE-DEMO-20261204-002', '流程测试员请假 1 天（已驳回演示）', 2100000000000000102, '2',
        '', '{"days":1,"reason":"流程演示：重新提交"}', DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), 100, 2100000000000000102, DATE_SUB(NOW(), INTERVAL 1 HOUR), '0');

INSERT INTO biz_flow_task (task_id, instance_id, node_id, node_sort, assignee_id, candidate_ids, status, comment_content, assign_time, handle_time, create_dept, create_by, create_time, del_flag)
VALUES (2100000000000000143, 2100000000000000132, 2100000000000000122, 2, 2100000000000000102, '', '2', '演示：请假天数不足，驳回',
        DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_SUB(NOW(), INTERVAL 30 MINUTE), 100, 2100000000000000102, DATE_SUB(NOW(), INTERVAL 1 HOUR), '0');

INSERT INTO biz_flow_history (history_id, instance_id, task_id, node_id, node_name, operator_id, action, comment_content, create_dept, create_by, create_time, del_flag)
VALUES
  (2100000000000000152, 2100000000000000132, NULL, NULL, '', 2100000000000000102, 'submit', '发起流程（演示数据）', 100, 2100000000000000102, DATE_SUB(NOW(), INTERVAL 1 HOUR), '0'),
  (2100000000000000153, 2100000000000000132, 2100000000000000143, 2100000000000000122, '直属主管审批', 2100000000000000102, 'reject', '演示：请假天数不足，驳回',
   100, 2100000000000000102, DATE_SUB(NOW(), INTERVAL 30 MINUTE), '0');

-- 10. 结果自检（应输出角色 1 条、用户 1 条、定义 1 条、节点 4 条、实例 2 条、任务 3 条、历史 3 条）
-- SELECT (SELECT COUNT(*) FROM sys_role WHERE role_id = 2100000000000000101) role_cnt,
--        (SELECT COUNT(*) FROM sys_user WHERE user_id = 2100000000000000102) user_cnt,
--        (SELECT COUNT(*) FROM biz_flow_definition WHERE flow_key = 'leave') def_cnt,
--        (SELECT COUNT(*) FROM biz_flow_node WHERE definition_id = 2100000000000000111) node_cnt,
--        (SELECT COUNT(*) FROM biz_flow_instance WHERE instance_id IN (2100000000000000131, 2100000000000000132)) inst_cnt,
--        (SELECT COUNT(*) FROM biz_flow_task WHERE instance_id IN (2100000000000000131, 2100000000000000132)) task_cnt,
--        (SELECT COUNT(*) FROM biz_flow_history WHERE instance_id IN (2100000000000000131, 2100000000000000132)) history_cnt;
