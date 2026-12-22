-- ----------------------------
-- AI 模型类型增加 RERANK（排序模型）/ IMAGE（图像模型）（PostgreSQL 版，对应 MySQL：script/sql/20261222_ai_model_type_rerank_image.sql）
-- 2026-12-22
--
-- 内容：
--   1) 字典 biz_ai_model_type 增加 RERANK（dict_code=97）、IMAGE（dict_code=98）；
--   2) 更新字典类型备注与 biz_ai_model.model_type 列注释。
-- 说明：增量脚本，在 postgres_20261222_ai_model_definition.sql、postgres_20261222_ai_model_type_embedding.sql 之后执行；
--       不新增表、不修改字段类型与约束。
-- 执行：psql -U root -d postgres -v ON_ERROR_STOP=1 -f script/sql/postgres/postgres_20261222_ai_model_type_rerank_image.sql
-- ----------------------------

SET client_encoding = 'UTF8';

BEGIN;

insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (97, 2, '排序模型', 'RERANK', 'biz_ai_model_type', '', 'warning', 'N', 100, 1, '2026-12-22 10:00:00', NULL, NULL, '排序模型（用于检索结果重排序，不参与对话与智能体场景选择）');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (98, 3, '图像模型', 'IMAGE', 'biz_ai_model_type', '', 'info', 'N', 100, 1, '2026-12-22 10:00:00', NULL, NULL, '图像模型（用于图像生成/编辑，不参与对话与智能体场景选择）');

update sys_dict_type set remark = 'AI 模型类型（对话/向量/排序/图像模型）' where dict_type = 'biz_ai_model_type';

COMMENT ON COLUMN biz_ai_model.model_type IS '模型类型（CHAT对话；EMBEDDING向量；RERANK排序；IMAGE图像）';

COMMIT;
