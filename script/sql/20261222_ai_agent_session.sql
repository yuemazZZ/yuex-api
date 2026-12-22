-- ----------------------------
-- AI 智能体会话记忆（Spring AI 2.1 Session API JDBC 仓库，MySQL 版）
-- 2026-12-22
--
-- 内容：新增 AI_SESSION / AI_SESSION_INDEX / AI_SESSION_EVENT 三张表（与官方 spring-ai-session-jdbc
--      2.1.0 的 schema-mysql.sql 一致；表名大写、id 使用 utf8mb4_bin 以保持大小写敏感语义）。
-- 说明：本脚本为增量脚本，不修改 V5 全量基线；在 20261222_ai_agent.sql 之后执行。
--       不新增菜单/字典；会话写入由 Spring AI DefaultSessionService + JdbcSessionRepository 负责。
-- 执行：mysql -u root -p axdxa-vue < script/sql/20261222_ai_agent_session.sql
-- ----------------------------

-- MySQL has no CREATE INDEX IF NOT EXISTS, so indexes are declared inline to keep the
-- script safe to re-run.
CREATE TABLE IF NOT EXISTS AI_SESSION (
    -- Keys are case-sensitive, as on the other databases, not compared with the server's
    -- case-insensitive default collation. utf8mb4_bin still ignores trailing spaces.
    id            VARCHAR(255)  COLLATE utf8mb4_bin NOT NULL PRIMARY KEY,
    created_at    DATETIME(6)   NOT NULL,
    expires_at    DATETIME(6),
    metadata      LONGTEXT      NOT NULL,
    event_version BIGINT        NOT NULL DEFAULT 0,
    INDEX idx_ai_session_expires_at (expires_at)
);

-- Indexed metadata attributes: one row per session and indexed attribute name (by
-- default the principal name). findByIndex(name, value) is one query over this table.
CREATE TABLE IF NOT EXISTS AI_SESSION_INDEX (
    session_id    VARCHAR(255)  COLLATE utf8mb4_bin NOT NULL,
    attr_name     VARCHAR(255)  COLLATE utf8mb4_bin NOT NULL,
    attr_value    VARCHAR(512)  COLLATE utf8mb4_bin NOT NULL,
    PRIMARY KEY (session_id, attr_name),
    INDEX idx_ai_session_index_name_value (attr_name, attr_value),
    CONSTRAINT fk_ai_session_index_session
        FOREIGN KEY (session_id) REFERENCES AI_SESSION (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS AI_SESSION_EVENT (
    seq             BIGINT        NOT NULL AUTO_INCREMENT,
    id              VARCHAR(255)  COLLATE utf8mb4_bin NOT NULL PRIMARY KEY,
    session_id      VARCHAR(255)  COLLATE utf8mb4_bin NOT NULL,
    timestamp       DATETIME(6)   NOT NULL,
    -- Sized for EventType.MAX_NAME_LENGTH
    event_type      VARCHAR(64)   NOT NULL DEFAULT 'MESSAGE',
    -- NULL for an event that is not a message
    message_type    VARCHAR(20),
    message_content LONGTEXT,
    -- Message parts and metadata, or the payload of an event that is not a message
    payload         LONGTEXT      NOT NULL,
    synthetic       TINYINT(1)    NOT NULL DEFAULT 0,
    metadata        LONGTEXT      NOT NULL,
    UNIQUE KEY uq_ai_session_event_seq (seq),
    INDEX idx_ai_session_event_session_seq (session_id, seq),
    -- The newest compaction boundary of a session, on every read of the active view
    INDEX idx_ai_session_event_session_type_seq (session_id, event_type, seq),
    CONSTRAINT fk_ai_session_event_session
        FOREIGN KEY (session_id) REFERENCES AI_SESSION (id) ON DELETE CASCADE
);
