package cn.axdxa.biz.ai.service;

import cn.axdxa.biz.ai.domain.bo.AiModelSceneBo;
import cn.axdxa.biz.ai.domain.vo.AiModelOptionVo;
import cn.axdxa.biz.ai.domain.vo.AiModelSceneVo;

import java.util.List;

/**
 * AI 模型场景配置 Service 接口
 *
 * @author axdxa
 * @date 2026-12-22
 */
public interface IAiModelSceneService {

    /**
     * 查询指定场景的配置（已挂载模型、默认模型与可新增候选模型）
     *
     * @param sceneCode 场景编码（须为 AiSceneCode 中的合法编码）
     * @return 场景配置视图
     */
    AiModelSceneVo getSceneConfig(String sceneCode);

    /**
     * 保存指定场景配置（物理删除旧挂载关系后按提交顺序整体重建）
     *
     * @param sceneCode 场景编码（须为 AiSceneCode 中的合法编码）
     * @param bo        默认模型ID与挂载模型ID列表（数组顺序即展示顺序）
     */
    void saveSceneConfig(String sceneCode, AiModelSceneBo bo);

    /**
     * 查询客户端可选模型选项（固定 client_chat 场景，仅返回启用模型且供应商启用的 CHAT 模型）
     *
     * @return 模型选项列表（白名单字段，不含 ID、供应商、上游模型、地址、凭据与默认采样参数）；无可用模型时返回空数组
     */
    List<AiModelOptionVo> listClientOptions();
}
