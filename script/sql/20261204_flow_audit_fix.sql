-- ----------------------------
-- 流程模块审计修复（2026-12-04）
--
-- 内容：1) 放宽会签/并行场景下 ID 集合字段长度；2) 补待办/已办/我的发起的排序与筛选索引。
-- 说明：本脚本只做结构与索引变更，不改数据、不加唯一约束（存量库可能有重复数据，
--       唯一约束需先查重清理后再单独加，见文件末尾的检查 SQL）。
-- 执行：mysqldump 前建议先备份 biz_flow_instance / biz_flow_task。
-- ----------------------------

-- 1. 当前节点集合与会签候选集合：varchar(500) 在会签人数较多时会被截断
ALTER TABLE `biz_flow_instance`
  MODIFY COLUMN `current_node_ids` varchar(2000) DEFAULT '' COMMENT '当前节点ID集合（逗号分隔，支持并行）';

ALTER TABLE `biz_flow_task`
  MODIFY COLUMN `candidate_ids` varchar(2000) DEFAULT '' COMMENT '候选处理人ID集合（逗号分隔，仅或签使用）';

-- 2. 待办/已办按时间排序，我的发起按 start_time 排序：补组合索引避免 filesort
ALTER TABLE `biz_flow_task`
  ADD KEY `idx_assignee_status_assign` (`assignee_id`, `status`, `assign_time`) USING BTREE,
  ADD KEY `idx_assignee_status_handle` (`assignee_id`, `status`, `handle_time`) USING BTREE;

ALTER TABLE `biz_flow_instance`
  ADD KEY `idx_initiator_start` (`initiator_id`, `start_time`) USING BTREE,
  ADD KEY `idx_status_start` (`status`, `start_time`) USING BTREE;

-- ----------------------------
-- 可选：查重后加唯一约束（默认不执行）
--
-- 3.1 同一实例同一节点同一处理人只应有一条未删除任务（防并发重复建链）：
-- SELECT instance_id, node_id, assignee_id, COUNT(*) c
-- FROM biz_flow_task
-- WHERE del_flag = '0'
-- GROUP BY instance_id, node_id, assignee_id HAVING c > 1;
-- 确认无重复后：
-- ALTER TABLE `biz_flow_task`
--   ADD UNIQUE KEY `uk_instance_node_assignee` (`instance_id`, `node_id`, `assignee_id`) USING BTREE;
--
-- 3.2 同一 flow_key 的版本号唯一（防并发新增版本产生重复版本）：
-- SELECT flow_key, version, COUNT(*) c
-- FROM biz_flow_definition
-- WHERE del_flag = '0'
-- GROUP BY flow_key, version HAVING c > 1;
-- 确认无重复后：
-- ALTER TABLE `biz_flow_definition`
--   ADD UNIQUE KEY `uk_flow_key_version` (`flow_key`, `version`) USING BTREE;
-- ----------------------------
