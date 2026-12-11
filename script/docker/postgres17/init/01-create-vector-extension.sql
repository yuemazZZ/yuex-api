-- =====================================================================
-- PostgreSQL 初始化脚本：启用 pgvector 向量扩展
-- 由 docker-entrypoint-initdb.d 在**数据目录为空时**首次启动自动执行；
-- 已初始化过的数据目录不会重跑本脚本，存量库请手动执行：
--   docker exec -it postgres17 psql -U root -d postgres -c "CREATE EXTENSION IF NOT EXISTS vector;"
-- =====================================================================

-- 向量类型 vector + ivfflat / hnsw 索引（镜像 pgvector/pgvector:0.8.7-pg17 自带 vector 0.8.7）
CREATE EXTENSION IF NOT EXISTS vector;

-- 常用文本相似度扩展，按需开启
-- CREATE EXTENSION IF NOT EXISTS pg_trgm;
