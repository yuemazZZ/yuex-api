package cn.axdxa.biz.ai.agent.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.util.Date;

/**
 * AI 智能体长期记忆对象 biz_ai_agent_memory
 *
 * <p>scope 为 agentCode + callerType + callerIdentity + userType + userId（不含 sessionKey）。
 * 借鉴 AutoMemoryTools 的类型化记忆与 key/name/description/content 语义，存储落数据库。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_agent_memory")
public class AiAgentMemory extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 记忆ID */
    @TableId(value = "memory_id")
    private Long memoryId;

    /** 智能体ID */
    private Long agentId;

    /** 智能体编码（冗余） */
    private String agentCode;

    /** 长期记忆 scope 的 sha256 */
    private String scopeHash;

    /** 调用来源（SERVICE/HTTP/ADMIN_DEBUG） */
    private String callerType;

    /** 调用方维度（HTTP=callerId；SERVICE=callerName；ADMIN_DEBUG=admin） */
    private String callerIdentity;

    /** 最终用户类型 */
    private String userType;

    /** 最终用户标识 */
    private String userId;

    /** 记忆类型（user/feedback/project/reference） */
    private String memoryType;

    /** 记忆 key（同一 scope 内唯一） */
    private String memoryKey;

    /** 记忆标题（索引展示） */
    private String name;

    /** 一句话描述（索引展示） */
    private String description;

    /** 记忆正文（Markdown） */
    private String content;

    /** 写入该记忆的运行记录ID */
    private Long sourceRunId;

    /** 过期时间（NULL 表示不过期） */
    private Date ttlAt;
}
