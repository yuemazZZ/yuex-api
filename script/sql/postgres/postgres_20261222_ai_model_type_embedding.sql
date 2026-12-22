-- ----------------------------
-- AI 模型类型增加 EMBEDDING（向量模型）（PostgreSQL 版，对应 MySQL：script/sql/20261222_ai_model_type_embedding.sql）
-- 2026-12-22
--
-- 内容：
--   1) 字典 biz_ai_model_type 增加 EMBEDDING（dict_code=96，紧接当前最大值 95）；
--   2) 更新字典类型备注与 biz_ai_model.model_type 列注释。
-- 说明：增量脚本，在 postgres_20261222_ai_model_definition.sql 之后执行；不新增表、不修改字段类型与约束。
-- 执行：psql -U root -d postgres -v ON_ERROR_STOP=1 -f script/sql/postgres/postgres_20261222_ai_model_type_embedding.sql
-- ----------------------------

SET client_encoding = 'UTF8';

BEGIN;

insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (96, 1, '向量模型', 'EMBEDDING', 'biz_ai_model_type', '', 'success', 'N', 100, 1, '2026-12-22 09:30:00', NULL, NULL, '向量模型（用于知识库/RAG 向量化，不参与对话与智能体场景选择）');

update sys_dict_type set remark = 'AI 模型类型（对话模型/向量模型）' where dict_type = 'biz_ai_model_type';

COMMENT ON COLUMN biz_ai_model.model_type IS '模型类型（CHAT对话；EMBEDDING向量）';

COMMIT;
