package cn.yuex.ai.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.domain.AiConfig;
import cn.yuex.ai.domain.bo.AiConfigBo;
import cn.yuex.ai.domain.vo.AiConfigVo;
import cn.yuex.ai.mapper.AiConfigMapper;
import cn.yuex.ai.service.IAiConfigService;
import cn.yuex.common.core.exception.ServiceException;
import cn.yuex.common.core.utils.MapstructUtils;
import cn.yuex.common.core.utils.StringUtils;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

/**
 * AI 配置服务实现
 *
 * <p>场景必须唯一（同一场景只允许一条未删除配置）：表上没有加唯一索引，
 * 是因为逻辑删除会让「删除后重建同场景」撞唯一键，这里改为应用层校验。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class AiConfigServiceImpl implements IAiConfigService {

    private final AiConfigMapper baseMapper;

    /**
     * 分页查询 AI 配置
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 配置分页列表
     */
    @Override
    public TableDataInfo<AiConfigVo> queryPageList(AiConfigBo bo, PageQuery pageQuery) {
        AiConfigBo query = bo == null ? new AiConfigBo() : bo;
        LambdaQueryWrapper<AiConfig> lqw = Wrappers.lambdaQuery();
        lqw.like(StringUtils.isNotBlank(query.getConfigName()), AiConfig::getConfigName, query.getConfigName());
        lqw.eq(StringUtils.isNotBlank(query.getScene()), AiConfig::getScene, query.getScene());
        lqw.eq(StringUtils.isNotBlank(query.getStatus()), AiConfig::getStatus, query.getStatus());
        // 默认配置排最前（Y 的字典序在 N 之后，这里显式按 isDefault 降序）
        lqw.orderByDesc(AiConfig::getIsDefault);
        lqw.orderByDesc(AiConfig::getUpdateTime);
        Page<AiConfigVo> page = baseMapper.selectVoPage(pageQuery.build(), lqw);
        return TableDataInfo.build(page);
    }

    /**
     * 查询 AI 配置详情
     *
     * @param configId 配置ID
     * @return 配置详情
     */
    @Override
    public AiConfigVo queryById(Long configId) {
        return baseMapper.selectVoById(configId);
    }

    /**
     * 新增 AI 配置
     *
     * @param bo 配置信息
     * @return 是否新增成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean insertByBo(AiConfigBo bo) {
        AiConfig add = MapstructUtils.convert(bo, AiConfig.class);
        // 1、未填的可选参数落默认值，免得库里有 null 时前端显示空白
        fillDefaults(add);
        // 2、场景唯一 + 默认配置互斥
        validateSceneUnique(add.getScene(), null);
        if (AiConstants.YES.equals(add.getIsDefault())) {
            clearDefault(null);
        }
        boolean flag = baseMapper.insert(add) > 0;
        if (flag) {
            bo.setConfigId(add.getConfigId());
        }
        return flag;
    }

    /**
     * 修改 AI 配置
     *
     * @param bo 配置信息
     * @return 是否修改成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateByBo(AiConfigBo bo) {
        AiConfig update = MapstructUtils.convert(bo, AiConfig.class);
        AiConfig existing = baseMapper.selectById(update.getConfigId());
        if (existing == null) {
            throw new ServiceException("配置不存在或已删除");
        }
        // 1、密钥留空表示不修改（表单不回显密钥），不能把已有密钥清空
        if (StringUtils.isBlank(update.getApiKey())) {
            update.setApiKey(null);
        }
        // 2、场景唯一（排除自己）+ 默认配置互斥
        validateSceneUnique(update.getScene(), update.getConfigId());
        if (AiConstants.YES.equals(update.getIsDefault())) {
            clearDefault(update.getConfigId());
        }
        return baseMapper.updateById(update) > 0;
    }

    /**
     * 删除 AI 配置
     *
     * @param ids 配置ID集合
     * @return 是否删除成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteByIds(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            throw new ServiceException("请选择要删除的配置");
        }
        return baseMapper.deleteByIds(ids) > 0;
    }

    /**
     * 按场景查询启用的配置
     *
     * @param scene 使用场景
     * @return 启用的配置；未配置时返回 null
     */
    @Override
    public AiConfig selectEnabledByScene(String scene) {
        if (StringUtils.isBlank(scene)) {
            return null;
        }
        LambdaQueryWrapper<AiConfig> lqw = Wrappers.lambdaQuery();
        lqw.eq(AiConfig::getScene, scene.trim());
        lqw.eq(AiConfig::getStatus, AiConstants.STATUS_ENABLED);
        lqw.orderByAsc(AiConfig::getConfigId);
        List<AiConfig> list = baseMapper.selectList(lqw);
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 查询默认启用配置
     *
     * @return 默认配置；没有任何启用配置时返回 null
     */
    @Override
    public AiConfig selectDefaultConfig() {
        // 1、优先 is_default = Y 的启用配置
        LambdaQueryWrapper<AiConfig> defaultWrapper = Wrappers.lambdaQuery();
        defaultWrapper.eq(AiConfig::getStatus, AiConstants.STATUS_ENABLED);
        defaultWrapper.eq(AiConfig::getIsDefault, AiConstants.YES);
        defaultWrapper.orderByAsc(AiConfig::getConfigId);
        List<AiConfig> defaults = baseMapper.selectList(defaultWrapper);
        if (!defaults.isEmpty()) {
            return defaults.get(0);
        }
        // 2、没标记默认时，回落到最早创建的启用配置，保证有配置就能用
        LambdaQueryWrapper<AiConfig> enabledWrapper = Wrappers.lambdaQuery();
        enabledWrapper.eq(AiConfig::getStatus, AiConstants.STATUS_ENABLED);
        enabledWrapper.orderByAsc(AiConfig::getConfigId);
        List<AiConfig> enabled = baseMapper.selectList(enabledWrapper);
        return enabled.isEmpty() ? null : enabled.get(0);
    }

    /**
     * 校验场景唯一
     *
     * @param scene             场景
     * @param excludeConfigId   需要排除的配置ID（编辑时排除自己）
     */
    private void validateSceneUnique(String scene, Long excludeConfigId) {
        LambdaQueryWrapper<AiConfig> lqw = Wrappers.lambdaQuery();
        lqw.eq(AiConfig::getScene, scene);
        lqw.ne(excludeConfigId != null, AiConfig::getConfigId, excludeConfigId);
        if (baseMapper.exists(lqw)) {
            throw new ServiceException("场景「{}」已存在配置，同一场景只能有一条启用的配置", scene);
        }
    }

    /**
     * 清除其他配置的默认标记（数据库层保证同一时间只有一条默认配置）
     *
     * @param excludeConfigId 需要保留的配置ID
     */
    private void clearDefault(Long excludeConfigId) {
        LambdaUpdateWrapper<AiConfig> updateWrapper = Wrappers.lambdaUpdate();
        updateWrapper.eq(AiConfig::getIsDefault, AiConstants.YES);
        updateWrapper.ne(excludeConfigId != null, AiConfig::getConfigId, excludeConfigId);
        updateWrapper.set(AiConfig::getIsDefault, AiConstants.NO);
        baseMapper.update(null, updateWrapper);
    }

    /**
     * 填充新增时的默认值
     *
     * @param config 配置实体
     */
    private void fillDefaults(AiConfig config) {
        if (StringUtils.isBlank(config.getRagEnabled())) {
            config.setRagEnabled(AiConstants.YES);
        }
        if (StringUtils.isBlank(config.getIsDefault())) {
            config.setIsDefault(AiConstants.NO);
        }
        if (StringUtils.isBlank(config.getStatus())) {
            config.setStatus(AiConstants.STATUS_ENABLED);
        }
        if (config.getTemperature() == null) {
            config.setTemperature(BigDecimal.valueOf(AiConstants.DEFAULT_TEMPERATURE));
        }
        if (config.getMaxTokens() == null) {
            config.setMaxTokens(AiConstants.DEFAULT_MAX_TOKENS);
        }
        if (config.getHistoryRounds() == null) {
            config.setHistoryRounds(AiConstants.DEFAULT_HISTORY_ROUNDS);
        }
        if (config.getRequestTimeout() == null) {
            config.setRequestTimeout(AiConstants.DEFAULT_REQUEST_TIMEOUT);
        }
        if (config.getRagTopK() == null) {
            config.setRagTopK(AiConstants.DEFAULT_RAG_TOP_K);
        }
        if (config.getRagMinScore() == null) {
            config.setRagMinScore(BigDecimal.valueOf(AiConstants.DEFAULT_RAG_MIN_SCORE));
        }
    }

}
