package cn.axdxa.biz.ai.mapper;

import cn.axdxa.biz.ai.domain.AiModelScene;
import cn.axdxa.biz.ai.domain.vo.AiModelSceneItemVo;
import cn.axdxa.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * AI 模型场景挂载 Mapper 接口（场景保存时整体替换、物理删除）
 *
 * @author axdxa
 * @date 2026-12-22
 */
public interface AiModelSceneMapper extends BaseMapperPlus<AiModelScene, AiModelSceneItemVo> {
}
