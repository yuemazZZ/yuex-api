package cn.axdxa.biz.ai.agent.domain.vo;

import cn.axdxa.biz.ai.agent.domain.dto.AgentConfigDTO;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * AI 智能体版本视图对象
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentVersionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 版本ID */
    private Long versionId;

    /** 智能体ID */
    private Long agentId;

    /** 版本号 */
    private Integer versionNo;

    /** 来源版本ID */
    private Long sourceVersionId;

    /** 变更说明 */
    private String changeLog;

    /** 发布时间（NULL 表示草稿） */
    private Date publishTime;

    /** 发布人 */
    private Long publishBy;

    /** 创建时间 */
    private Date createTime;

    /** 更新时间 */
    private Date updateTime;

    /** 是否草稿 */
    private Boolean draft;

    /** 是否当前已发布版本 */
    private Boolean published;

    /** 是否当前草稿 */
    private Boolean currentDraft;

    /** 配置（仅版本详情返回） */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private AgentConfigDTO config;
}
