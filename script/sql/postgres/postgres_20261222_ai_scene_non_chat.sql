-- ----------------------------
-- AI 应用场景增加 EMBEDDING / RERANK / IMAGE 场景（PostgreSQL 版，对应 MySQL：script/sql/20261222_ai_scene_non_chat.sql）
-- 2026-12-22
--
-- 内容：
--   1) 字典 biz_ai_scene_code 增加 embedding（向量化）、rerank（重排序）、image（图像生成）；
--   2) 更新字典类型备注与 biz_ai_model_scene.scene_code 列注释。
-- 说明：增量脚本，在 postgres_20261222_ai_model_type_rerank_image.sql 之后执行；不新增表、不修改字段类型与约束。
-- 执行：psql -U root -d postgres -v ON_ERROR_STOP=1 -f script/sql/postgres/postgres_20261222_ai_scene_non_chat.sql
-- ----------------------------

SET client_encoding = 'UTF8';

BEGIN;

insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (99, 2, '向量化', 'embedding', 'biz_ai_scene_code', '', 'info', 'N', 100, 1, '2026-12-22 10:30:00', NULL, NULL, '向量化（知识库/RAG 检索；仅接受 EMBEDDING 模型）');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (100, 3, '重排序', 'rerank', 'biz_ai_scene_code', '', 'warning', 'N', 100, 1, '2026-12-22 10:30:00', NULL, NULL, '重排序（检索结果重排；仅接受 RERANK 模型）');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values (101, 4, '图像生成', 'image', 'biz_ai_scene_code', '', 'danger', 'N', 100, 1, '2026-12-22 10:30:00', NULL, NULL, '图像生成（图像生成/编辑；仅接受 IMAGE 模型）');

update sys_dict_type set remark = 'AI 模型可用场景（对话/向量化/重排序/图像生成）' where dict_type = 'biz_ai_scene_code';

COMMENT ON COLUMN biz_ai_model_scene.scene_code IS '场景编码（client_chat/agent/embedding/rerank/image；由后端枚举维护）';

COMMIT;
