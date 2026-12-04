package cn.yuex.ai.domain;

import cn.yuex.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * AI 消息对象 biz_ai_message
 *
 * <p>用户提问与助手回答都落这张表：会话回放、上下文拼接、token 统计都从这里取。
 * {@code refJson} 保存本次回答命中的知识库切片（JSON 数组），列名刻意避开 MySQL 保留字
 * {@code references}。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_message")
public class AiMessage extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 消息ID
     */
    @TableId(value = "message_id")
    private Long messageId;

    /**
     * 会话ID
     */
    private Long conversationId;

    /**
     * 角色（system / user / assistant，见 {@link cn.yuex.ai.enums.AiMessageRole}）
     */
    private String role;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 状态（0成功 1失败，见 {@link cn.yuex.ai.enums.AiMessageStatus}）
     */
    private String status;

    /**
     * 失败原因（模型报错 / 客户端提前断开）
     */
    private String errorMsg;

    /**
     * 实际使用的模型
     */
    private String model;

    /**
     * 输入 token 数（模型返回的任务用量）
     */
    private Integer promptTokens;

    /**
     * 输出 token 数
     */
    private Integer completionTokens;

    /**
     * 总 token 数
     */
    private Integer totalTokens;

    /**
     * 本次回答耗时（毫秒）
     */
    private Integer latencyMs;

    /**
     * 知识库引用（JSON 数组，元素为 AiReferenceVo）
     */
    @TableField("ref_json")
    private String refJson;

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;

}
