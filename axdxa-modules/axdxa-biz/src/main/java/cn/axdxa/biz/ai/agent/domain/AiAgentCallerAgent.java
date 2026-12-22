package cn.axdxa.biz.ai.agent.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * AI 智能体调用方授权对象 biz_ai_agent_caller_agent（保存时整体替换）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_agent_caller_agent")
public class AiAgentCallerAgent extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 调用方智能体授权ID */
    @TableId(value = "caller_agent_id")
    private Long callerAgentId;

    /** 调用方ID */
    private Long callerId;

    /** 被授权可调用的智能体ID */
    private Long agentId;
}
