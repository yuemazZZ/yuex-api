package cn.yuex.ai.domain.bo;

import cn.yuex.ai.domain.AiKnowledge;
import cn.yuex.common.core.validate.AddGroup;
import cn.yuex.common.core.validate.EditGroup;
import cn.yuex.common.core.validate.dicts.DictPattern;
import cn.yuex.common.mybatis.core.domain.BaseEntity;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * AI 知识库文档业务对象 biz_ai_knowledge
 *
 * @author yuex
 * @date 2026-12-04
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = AiKnowledge.class, reverseConvertGenerate = false)
public class AiKnowledgeBo extends BaseEntity {

    /**
     * 知识ID
     */
    @NotNull(message = "知识ID不能为空", groups = { EditGroup.class })
    private Long knowledgeId;

    /**
     * 标题
     */
    @NotBlank(message = "标题不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 200, message = "标题长度不能超过 200 个字符", groups = { AddGroup.class, EditGroup.class })
    private String title;

    /**
     * 分类（自由文本，便于检索时按业务域筛选，如「登录认证」「审批流程」）
     */
    @Size(max = 50, message = "分类长度不能超过 50 个字符", groups = { AddGroup.class, EditGroup.class })
    private String category;

    /**
     * 正文（保存时自动切片）
     */
    @NotBlank(message = "正文不能为空", groups = { AddGroup.class, EditGroup.class })
    private String content;

    /**
     * 关键词（补充同义词，参与召回打分，逗号或空格分隔）
     */
    @Size(max = 500, message = "关键词长度不能超过 500 个字符", groups = { AddGroup.class, EditGroup.class })
    private String keywords;

    /**
     * 状态（0启用 1停用）
     */
    @DictPattern(dictType = "sys_normal_disable", separator = "", message = "状态取值无效", groups = { AddGroup.class, EditGroup.class })
    private String status;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注长度不能超过 500 个字符", groups = { AddGroup.class, EditGroup.class })
    private String remark;

}
