package cn.axdxa.biz.ai.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * AI 模型场景配置保存业务对象（整体替换该场景的挂载关系）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiModelSceneBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 默认模型ID（可为空；非空时必须在 modelIds 中，且模型与供应商均为启用状态）
     */
    private Long defaultModelId;

    /**
     * 场景挂载的模型ID列表（数组顺序即场景展示顺序；为空表示清空该场景）
     */
    private List<Long> modelIds;
}
