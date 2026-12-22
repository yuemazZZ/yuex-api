package cn.axdxa.biz.ai.agent.domain.vo;

import cn.axdxa.biz.ai.agent.domain.dto.AgentConfigDTO;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * AI 智能体视图对象
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 智能体ID */
    private Long agentId;

    /** 智能体编码 */
    private String agentCode;

    /** 智能体名称 */
    private String agentName;

    /** 说明 */
    private String description;

    /** 图标 */
    private String icon;

    /** 状态（0启用 1停用） */
    private String status;

    /** 派生状态：UNPUBLISHED / PUBLISHED / DISABLED */
    private String state;

    /** 当前草稿版本ID */
    private Long draftVersionId;

    /** 当前草稿版本号 */
    private Integer draftVersionNo;

    /** 已发布版本ID（NULL 表示未发布） */
    private Long publishedVersionId;

    /** 已发布版本号 */
    private Integer publishedVersionNo;

    /** 已发布版本的发布时间 */
    private Date publishedTime;

    /** 默认模型编码（草稿优先） */
    private String defaultModelCode;

    /** 排序 */
    private Integer sortOrder;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private Date createTime;

    /** 更新时间 */
    private Date updateTime;

    /** 草稿配置（仅详情接口返回） */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private AgentConfigDTO draftConfig;
}
