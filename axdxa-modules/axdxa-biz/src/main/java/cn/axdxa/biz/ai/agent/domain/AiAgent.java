package cn.axdxa.biz.ai.agent.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * AI 智能体定义对象 biz_ai_agent
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_agent")
public class AiAgent extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 智能体ID */
    @TableId(value = "agent_id")
    private Long agentId;

    /** 智能体编码（后端调用标识，创建后不可改） */
    private String agentCode;

    /** 智能体名称 */
    private String agentName;

    /** 说明 */
    private String description;

    /** 图标 */
    private String icon;

    /** 状态（0启用 1停用） */
    private String status;

    /** 当前草稿版本ID */
    private Long draftVersionId;

    /** 当前已发布版本ID（NULL 表示从未发布） */
    private Long publishedVersionId;

    /** 排序 */
    private Integer sortOrder;

    /** 备注 */
    private String remark;

    /** 删除标志（0存在 1删除） */
    @TableLogic
    private String delFlag;
}
