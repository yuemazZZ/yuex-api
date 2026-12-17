-- ----------------------------
-- 流程模块审计修复（PostgreSQL 版，对应 MySQL：script/sql/20261204_flow_audit_fix.sql）
-- 2026-12-04 制定；PostgreSQL 方言版随 MySQL V5 基线同步（2026-12-17）
--
-- 内容：
--   1) 放宽会签/并行场景下 ID 集合字段长度（varchar(500) -> varchar(2000)）；
--   2) 补充「待办 / 已办 / 我的发起」排序与筛选索引。
-- 说明：本脚本只做结构与索引变更，不改数据、不加唯一约束（存量库可能有重复数据，
--       唯一约束需先查重清理后再单独添加，见文件末尾的检查 SQL）。
-- 前置：先执行 script/sql/postgres/postgres_ry_vue_5.X.sql（应用库基线）。
-- 执行：psql -U root -d postgres -v ON_ERROR_STOP=1 -f script/sql/postgres/postgres_20261204_flow_audit_fix.sql
-- ----------------------------

SET client_encoding = 'UTF8';

BEGIN;

-- 1. 当前节点集合与会签候选人集合：varchar(500) 在会签人数较多时会被截断
ALTER TABLE biz_flow_instance
    ALTER COLUMN current_node_ids TYPE varchar(2000);

ALTER TABLE biz_flow_task
    ALTER COLUMN candidate_ids TYPE varchar(2000);

COMMENT ON COLUMN biz_flow_instance.current_node_ids IS '当前节点ID集合（逗号分隔，支持并行）';
COMMENT ON COLUMN biz_flow_task.candidate_ids IS '候选处理人ID集合（逗号分隔，仅或签使用）';

-- 2. 待办/已办按时间排序，我的发起按 start_time 排序：补组合索引避免排序
CREATE INDEX idx_assignee_status_assign ON biz_flow_task (assignee_id, status, assign_time);
CREATE INDEX idx_assignee_status_handle ON biz_flow_task (assignee_id, status, handle_time);
CREATE INDEX idx_initiator_start ON biz_flow_instance (initiator_id, start_time);
CREATE INDEX idx_status_start ON biz_flow_instance (status, start_time);

-- ----------------------------
-- 可选：查重后加唯一约束（默认不执行）
-- ----------------------------
-- 3.1 同一实例同一节点同一处理人只应有一条未删除任务（防并发重复建链）：
-- SELECT instance_id, node_id, assignee_id, COUNT(*) AS c
-- FROM biz_flow_task
-- WHERE del_flag = '0'
-- GROUP BY instance_id, node_id, assignee_id HAVING COUNT(*) > 1;
-- 确认无重复后：
-- ALTER TABLE biz_flow_task
--   ADD CONSTRAINT uk_biz_flow_task_instance_node_assignee UNIQUE (instance_id, node_id, assignee_id);
--
-- 3.2 同一 flow_key 的版本号唯一（防并发新增版本产生重复版本）：
-- SELECT flow_key, version, COUNT(*) AS c
-- FROM biz_flow_definition
-- WHERE del_flag = '0'
-- GROUP BY flow_key, version HAVING COUNT(*) > 1;
-- 确认无重复后：
-- ALTER TABLE biz_flow_definition
--   ADD CONSTRAINT uk_biz_flow_definition_flow_key_version UNIQUE (flow_key, version);

COMMIT;
