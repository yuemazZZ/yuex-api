package cn.yuex.ai.service;

import cn.yuex.ai.domain.AiConfig;
import cn.yuex.ai.domain.bo.AiConfigBo;
import cn.yuex.ai.domain.vo.AiConfigVo;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;

import java.util.Collection;

/**
 * AI 配置服务
 *
 * @author yuex
 * @date 2026-12-04
 */
public interface IAiConfigService {

    /**
     * 分页查询 AI 配置
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 配置分页列表
     */
    TableDataInfo<AiConfigVo> queryPageList(AiConfigBo bo, PageQuery pageQuery);

    /**
     * 查询 AI 配置详情
     *
     * @param configId 配置ID
     * @return 配置详情
     */
    AiConfigVo queryById(Long configId);

    /**
     * 新增 AI 配置
     *
     * @param bo 配置信息
     * @return 是否新增成功
     */
    Boolean insertByBo(AiConfigBo bo);

    /**
     * 修改 AI 配置
     *
     * @param bo 配置信息
     * @return 是否修改成功
     */
    Boolean updateByBo(AiConfigBo bo);

    /**
     * 删除 AI 配置
     *
     * @param ids 配置ID集合
     * @return 是否删除成功
     */
    Boolean deleteByIds(Collection<Long> ids);

    /**
     * 按场景查询启用的配置
     *
     * @param scene 使用场景
     * @return 启用的配置；未配置时返回 null
     */
    AiConfig selectEnabledByScene(String scene);

    /**
     * 查询默认启用配置（场景未命中时回落）
     *
     * <p>优先取 {@code is_default = Y} 的启用配置；没有标记时取启用配置里最早创建的一条，
     * 保证只要有一条启用配置就能对话。</p>
     *
     * @return 默认配置；没有任何启用配置时返回 null
     */
    AiConfig selectDefaultConfig();

}
