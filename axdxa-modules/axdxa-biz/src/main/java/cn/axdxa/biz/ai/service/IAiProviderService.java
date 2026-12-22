package cn.axdxa.biz.ai.service;

import cn.axdxa.biz.ai.domain.bo.AiProviderBo;
import cn.axdxa.biz.ai.domain.bo.AiProviderQueryBo;
import cn.axdxa.biz.ai.domain.bo.AiProviderStatusBo;
import cn.axdxa.biz.ai.domain.vo.AiProviderVo;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;

import java.util.Collection;

/**
 * AI 供应商 Service 接口
 *
 * @author axdxa
 * @date 2026-12-22
 */
public interface IAiProviderService {

    /**
     * 分页查询供应商列表（按 sort_order 升序、create_time 降序）
     *
     * @param bo        查询条件（providerName 模糊、protocol、status 精确）
     * @param pageQuery 分页参数
     * @return 供应商分页列表（不含凭据密文）
     */
    TableDataInfo<AiProviderVo> queryPageList(AiProviderQueryBo bo, PageQuery pageQuery);

    /**
     * 查询供应商详情
     *
     * @param providerId 供应商ID
     * @return 供应商详情（不含凭据密文）；不存在或已删除时返回 null
     */
    AiProviderVo queryById(Long providerId);

    /**
     * 新增供应商基础信息（服务端强制新建为停用，不接受密钥）
     *
     * @param bo 供应商基础信息
     * @return 新增的供应商ID
     */
    Long insertByBo(AiProviderBo bo);

    /**
     * 修改供应商基础信息（不修改状态与凭据）
     *
     * @param bo 供应商基础信息（必须包含 providerId）
     */
    void updateByBo(AiProviderBo bo);

    /**
     * 启用/停用供应商
     *
     * <p>启用前必须已配置凭据；停用前该供应商下不能存在任何场景默认模型。</p>
     *
     * @param bo 供应商ID与目标状态
     */
    void changeStatus(AiProviderStatusBo bo);

    /**
     * 批量删除供应商（逻辑删除）
     *
     * <p>存在未删除模型引用时拒绝删除；删除时同步清空凭据密文、掩码与密钥版本。</p>
     *
     * @param providerIds 供应商ID集合
     */
    void deleteByIds(Collection<Long> providerIds);

    /**
     * 写入/轮换供应商 API Key（加密存储、只写不读）
     *
     * @param providerId 供应商ID
     * @param apiKey     API Key 明文（仅在服务端加密落库，不返回、不记录日志）
     */
    void saveCredential(Long providerId, String apiKey);

    /**
     * 清空供应商凭据（仅停用状态允许）
     *
     * @param providerId 供应商ID
     */
    void clearCredential(Long providerId);
}
