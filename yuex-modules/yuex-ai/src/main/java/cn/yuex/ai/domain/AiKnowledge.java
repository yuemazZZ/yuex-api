package cn.yuex.ai.domain;

import cn.yuex.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * AI 知识库文档对象 biz_ai_knowledge
 *
 * <p>管理员录入的「系统使用说明 / 常见问题」原文；保存时按段落切成
 * {@link AiKnowledgeChunk} 切片，检索命中切片后再拼进提示词。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_knowledge")
public class AiKnowledge extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 知识ID
     */
    @TableId(value = "knowledge_id")
    private Long knowledgeId;

    /**
     * 标题（同时作为召回结果的引用标题）
     */
    private String title;

    /**
     * 分类（自由文本，如「登录认证」「审批流程」）
     */
    private String category;

    /**
     * 正文（保存时按段落切片）
     */
    private String content;

    /**
     * 关键词（补充同义词，参与召回打分，逗号或空格分隔）
     */
    private String keywords;

    /**
     * 切片数量（保存时重新计算）
     */
    private Integer chunkCount;

    /**
     * 状态（0启用 1停用；停用的文档不参与召回）
     */
    private String status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;

}
