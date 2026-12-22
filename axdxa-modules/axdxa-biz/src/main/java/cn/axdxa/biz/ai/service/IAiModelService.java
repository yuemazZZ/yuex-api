package cn.axdxa.biz.ai.service;

import cn.axdxa.biz.ai.domain.bo.AiModelBo;
import cn.axdxa.biz.ai.domain.bo.AiModelStatusBo;
import cn.axdxa.biz.ai.domain.vo.AiModelVo;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;

import java.util.Collection;

/**
 * AI 模型定义 Service 接口
 *
 * @author axdxa
 * @date 2026-12-22
 */
public interface IAiModelService {

    /**
     * 分页查询模型列表（按 sort_order 升序、create_time 降序，并补齐供应商名称/状态）
     *
     * @param bo        查询条件（modelName/modelCode 模糊，providerId/modelType/status 精确）
     * @param pageQuery 分页参数
     * @return 模型分页列表（不含凭据信息）
     */
    TableDataInfo<AiModelVo> queryPageList(AiModelBo bo, PageQuery pageQuery);

    /**
     * 查询模型详情（补齐供应商名称/状态）
     *
     * @param modelId 模型ID
     * @return 模型详情；不存在或已删除时返回 null
     */
    AiModelVo queryById(Long modelId);

    /**
     * 新增模型定义
     *
     * @param bo 模型定义（modelCode 必填、全局唯一；modelType 为空默认 CHAT；status 为空默认启用）
     * @return 新增的模型ID
     */
    Long insertByBo(AiModelBo bo);

    /**
     * 修改模型定义（modelCode 不可修改；status 为空时保留原值）
     *
     * @param bo 模型定义（必须包含 modelId）
     */
    void updateByBo(AiModelBo bo);

    /**
     * 启用/停用模型
     *
     * <p>停用前该模型不能是任一场景的默认模型；启用不强制要求供应商已启用。</p>
     *
     * @param bo 模型ID与目标状态
     */
    void changeStatus(AiModelStatusBo bo);

    /**
     * 批量删除模型（逻辑删除）
     *
     * <p>存在场景挂载引用（含非默认项）时拒绝删除。</p>
     *
     * @param modelIds 模型ID集合
     */
    void deleteByIds(Collection<Long> modelIds);
}
