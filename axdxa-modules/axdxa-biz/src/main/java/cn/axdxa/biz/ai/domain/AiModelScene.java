package cn.axdxa.biz.ai.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * AI 模型场景挂载对象 biz_ai_model_scene（场景保存时整体替换，物理删除）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_model_scene")
public class AiModelScene extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 场景模型关联ID
     */
    @TableId(value = "scene_model_id")
    private Long sceneModelId;

    /**
     * 场景编码（client_chat 客户端对话、agent 智能体、embedding 向量化、rerank 重排序、image 图像生成）
     */
    private String sceneCode;

    /**
     * 模型ID（逻辑关联 biz_ai_model.model_id）
     */
    private Long modelId;

    /**
     * 是否为该场景默认模型
     */
    private Boolean isDefault;

    /**
     * 场景内展示顺序（升序）
     */
    private Integer sortOrder;
}
