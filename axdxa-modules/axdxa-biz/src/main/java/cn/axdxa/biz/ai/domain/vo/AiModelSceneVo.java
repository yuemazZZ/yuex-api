package cn.axdxa.biz.ai.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * AI 模型场景配置视图对象
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiModelSceneVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 场景编码
     */
    private String sceneCode;

    /**
     * 场景名称
     */
    private String sceneName;

    /**
     * 默认模型ID（未配置或默认模型已不存在时为空）
     */
    private Long defaultModelId;

    /**
     * 场景已挂载的模型列表（按场景 sort_order 升序；包含已停用的模型/供应商项，供管理展示与移除）
     */
    private List<AiModelSceneItemVo> items;

    /**
     * 可新增挂载的候选模型列表（仅未删除、类型匹配当前场景、模型启用、供应商启用且尚未挂载到该场景的模型）
     */
    private List<AiModelSceneItemVo> availableModels;
}
