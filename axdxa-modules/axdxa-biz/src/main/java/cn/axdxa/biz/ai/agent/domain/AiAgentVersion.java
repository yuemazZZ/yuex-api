package cn.axdxa.biz.ai.agent.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.util.Date;

/**
 * AI 智能体版本快照对象 biz_ai_agent_version
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_agent_version")
public class AiAgentVersion extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 版本ID */
    @TableId(value = "version_id")
    private Long versionId;

    /** 智能体ID */
    private Long agentId;

    /** 版本号（同一智能体从1递增） */
    private Integer versionNo;

    /** 来源版本ID（回滚/克隆时记录） */
    private Long sourceVersionId;

    /** 配置快照（AgentConfigDTO 序列化） */
    private String configJson;

    /** 变更说明 */
    private String changeLog;

    /** 发布时间（NULL 表示草稿） */
    private Date publishTime;

    /** 发布人 */
    private Long publishBy;
}
