-- ----------------------------
-- AI 智能体长期记忆（PostgreSQL 版，对应 MySQL：script/sql/20261222_ai_agent_memory.sql）
-- 2026-12-22
-- ----------------------------

CREATE TABLE biz_ai_agent_memory (
    memory_id          bigint         NOT NULL,
    agent_id           bigint         NOT NULL,
    agent_code         varchar(64)    NOT NULL,
    scope_hash         char(64)       NOT NULL,
    caller_type        varchar(16)    NOT NULL,
    caller_identity    varchar(128)   NOT NULL,
    user_type          varchar(32)    NOT NULL,
    user_id            varchar(128)   NOT NULL,
    memory_type        varchar(20)    NOT NULL,
    memory_key         varchar(100)   NOT NULL,
    name               varchar(150)   NOT NULL,
    description        varchar(300)   NOT NULL,
    content            text           NOT NULL,
    source_run_id      bigint,
    ttl_at             timestamp,
    create_dept        bigint,
    create_by          bigint,
    create_time        timestamp,
    update_by          bigint,
    update_time        timestamp,
    CONSTRAINT pk_biz_ai_agent_memory PRIMARY KEY (memory_id)
);

COMMENT ON TABLE biz_ai_agent_memory IS 'AI 智能体长期记忆表';
COMMENT ON COLUMN biz_ai_agent_memory.memory_id IS '记忆ID';
COMMENT ON COLUMN biz_ai_agent_memory.agent_id IS '智能体ID';
COMMENT ON COLUMN biz_ai_agent_memory.agent_code IS '智能体编码（冗余）';
COMMENT ON COLUMN biz_ai_agent_memory.scope_hash IS '长期记忆 scope 的 sha256（agentCode:callerType:callerIdentity:userType:userId）';
COMMENT ON COLUMN biz_ai_agent_memory.caller_type IS '调用来源（SERVICE/HTTP/ADMIN_DEBUG）';
COMMENT ON COLUMN biz_ai_agent_memory.caller_identity IS '调用方维度（HTTP=callerId；SERVICE=callerName；ADMIN_DEBUG=admin）';
COMMENT ON COLUMN biz_ai_agent_memory.user_type IS '最终用户类型';
COMMENT ON COLUMN biz_ai_agent_memory.user_id IS '最终用户标识';
COMMENT ON COLUMN biz_ai_agent_memory.memory_type IS '记忆类型（user/feedback/project/reference）';
COMMENT ON COLUMN biz_ai_agent_memory.memory_key IS '记忆 key（同一 scope 内唯一，类似文件名）';
COMMENT ON COLUMN biz_ai_agent_memory.name IS '记忆标题（索引展示）';
COMMENT ON COLUMN biz_ai_agent_memory.description IS '一句话描述（索引展示，用于判断是否需要查看）';
COMMENT ON COLUMN biz_ai_agent_memory.content IS '记忆正文（Markdown）';
COMMENT ON COLUMN biz_ai_agent_memory.source_run_id IS '写入该记忆的运行记录ID（审计用）';
COMMENT ON COLUMN biz_ai_agent_memory.ttl_at IS '过期时间（NULL 表示不过期）';
COMMENT ON COLUMN biz_ai_agent_memory.create_dept IS '创建部门';
COMMENT ON COLUMN biz_ai_agent_memory.create_by IS '创建者';
COMMENT ON COLUMN biz_ai_agent_memory.create_time IS '创建时间';
COMMENT ON COLUMN biz_ai_agent_memory.update_by IS '更新者';
COMMENT ON COLUMN biz_ai_agent_memory.update_time IS '更新时间';

CREATE UNIQUE INDEX uk_biz_ai_agent_memory_scope_key ON biz_ai_agent_memory (scope_hash, memory_key);
CREATE INDEX idx_biz_ai_agent_memory_scope_updated ON biz_ai_agent_memory (scope_hash, update_time);
CREATE INDEX idx_biz_ai_agent_memory_ttl ON biz_ai_agent_memory (ttl_at);
CREATE INDEX idx_biz_ai_agent_memory_agent ON biz_ai_agent_memory (agent_id);
