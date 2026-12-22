package cn.axdxa.biz.ai.service.impl;

import cn.axdxa.biz.ai.domain.AiModel;
import cn.axdxa.biz.ai.domain.AiModelScene;
import cn.axdxa.biz.ai.domain.AiProvider;
import cn.axdxa.biz.ai.domain.bo.AiProviderBo;
import cn.axdxa.biz.ai.domain.bo.AiProviderQueryBo;
import cn.axdxa.biz.ai.domain.bo.AiProviderStatusBo;
import cn.axdxa.biz.ai.domain.vo.AiProviderVo;
import cn.axdxa.biz.ai.enums.AiProviderProtocol;
import cn.axdxa.biz.ai.enums.AiStatus;
import cn.axdxa.biz.ai.mapper.AiModelMapper;
import cn.axdxa.biz.ai.mapper.AiModelSceneMapper;
import cn.axdxa.biz.ai.mapper.AiProviderMapper;
import cn.axdxa.biz.ai.security.AiCredentialCipher;
import cn.axdxa.biz.ai.service.IAiProviderService;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.MapstructUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.json.utils.JsonUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * AI 供应商 Service 业务层处理
 *
 * @author axdxa
 * @date 2026-12-22
 */
@RequiredArgsConstructor
@Service
public class AiProviderServiceImpl implements IAiProviderService {

    /**
     * 供应商数据访问层
     */
    private final AiProviderMapper baseMapper;

    /**
     * 模型数据访问层（删除供应商前校验模型引用、停用前校验场景默认模型）
     */
    private final AiModelMapper modelMapper;

    /**
     * 场景挂载数据访问层（停用供应商前校验默认模型引用）
     */
    private final AiModelSceneMapper sceneMapper;

    /**
     * 凭据加解密组件（AES-256-GCM，只写不读）
     */
    private final AiCredentialCipher credentialCipher;

    /**
     * 分页查询供应商列表（按 sort_order 升序、create_time 降序）
     *
     * @param bo        查询条件（providerName 模糊、protocol、status 精确）
     * @param pageQuery 分页参数
     * @return 供应商分页列表（不含凭据密文）
     */
    @Override
    public TableDataInfo<AiProviderVo> queryPageList(AiProviderQueryBo bo, PageQuery pageQuery) {
        AiProviderQueryBo query = bo == null ? new AiProviderQueryBo() : bo;
        LambdaQueryWrapper<AiProvider> lqw = Wrappers.lambdaQuery();
        lqw.like(StringUtils.isNotBlank(query.getProviderName()), AiProvider::getProviderName, StringUtils.trim(query.getProviderName()));
        lqw.eq(StringUtils.isNotBlank(query.getProtocol()), AiProvider::getProtocol, StringUtils.trim(query.getProtocol()));
        lqw.eq(StringUtils.isNotBlank(query.getStatus()), AiProvider::getStatus, StringUtils.trim(query.getStatus()));
        lqw.orderByAsc(AiProvider::getSortOrder)
            .orderByDesc(AiProvider::getCreateTime)
            .orderByDesc(AiProvider::getProviderId);
        // 逻辑删除由 MyBatis-Plus 自动追加 del_flag = '0'；先查实体再转换为 VO，以便计算 hasCredential 且不暴露密文
        Page<AiProvider> entityPage = baseMapper.selectPage(pageQuery.build(), lqw);
        List<AiProviderVo> voList = entityPage.getRecords().stream().map(this::toVo).collect(Collectors.toList());
        Page<AiProviderVo> voPage = new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        voPage.setRecords(voList);
        return TableDataInfo.build(voPage);
    }

    /**
     * 查询供应商详情
     *
     * @param providerId 供应商ID
     * @return 供应商详情（不含凭据密文）；不存在或已删除时返回 null
     */
    @Override
    public AiProviderVo queryById(Long providerId) {
        if (providerId == null) {
            return null;
        }
        return toVo(baseMapper.selectById(providerId));
    }

    /**
     * 新增供应商基础信息（服务端强制新建为停用，不接受密钥）
     *
     * @param bo 供应商基础信息
     * @return 新增的供应商ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insertByBo(AiProviderBo bo) {
        if (bo == null) {
            throw new ServiceException("供应商信息不能为空");
        }
        AiProvider entity = new AiProvider();
        entity.setProviderName(requireTrimmed(bo.getProviderName(), "供应商名称不能为空"));
        entity.setProtocol(normalizeProtocol(bo.getProtocol()));
        entity.setBaseUrl(normalizeBaseUrl(bo.getBaseUrl()));
        entity.setConfigJson(normalizeConfigJson(bo.getConfigJson()));
        entity.setSortOrder(normalizeSortOrder(bo.getSortOrder()));
        entity.setRemark(StringUtils.trimToNull(bo.getRemark()));
        // 新建只允许停用状态，且不接受任何密钥；凭据必须通过独立凭据接口写入
        entity.setStatus(AiStatus.DISABLED.getCode());
        entity.setCredentialCiphertext(null);
        entity.setCredentialHint("");
        entity.setCredentialKeyVersion(null);
        entity.setDelFlag("0");
        baseMapper.insert(entity);
        return entity.getProviderId();
    }

    /**
     * 修改供应商基础信息（不修改状态与凭据）
     *
     * @param bo 供应商基础信息（必须包含 providerId）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateByBo(AiProviderBo bo) {
        if (bo == null || bo.getProviderId() == null) {
            throw new ServiceException("供应商ID不能为空");
        }
        AiProvider existing = requireProvider(bo.getProviderId());
        String providerName = requireTrimmed(bo.getProviderName(), "供应商名称不能为空");
        String protocol = normalizeProtocol(bo.getProtocol());
        String baseUrl = normalizeBaseUrl(bo.getBaseUrl());
        String configJson = normalizeConfigJson(bo.getConfigJson());
        Integer sortOrder = normalizeSortOrder(bo.getSortOrder());
        String remark = StringUtils.trimToNull(bo.getRemark());
        // 显式 set 基础信息字段（含允许清空的 configJson/remark），不触碰 status 与凭据相关字段
        LambdaUpdateWrapper<AiProvider> luw = Wrappers.lambdaUpdate();
        luw.eq(AiProvider::getProviderId, existing.getProviderId());
        luw.set(AiProvider::getProviderName, providerName);
        luw.set(AiProvider::getProtocol, protocol);
        luw.set(AiProvider::getBaseUrl, baseUrl);
        luw.set(AiProvider::getConfigJson, configJson);
        luw.set(AiProvider::getSortOrder, sortOrder);
        luw.set(AiProvider::getRemark, remark);
        // 传入空实体用于触发 updateBy/updateTime 自动填充
        int rows = baseMapper.update(new AiProvider(), luw);
        if (rows <= 0) {
            throw new ServiceException("供应商不存在或已被删除");
        }
    }

    /**
     * 启用/停用供应商
     *
     * <p>启用前必须已配置凭据；停用前该供应商下不能存在任何场景默认模型。</p>
     *
     * @param bo 供应商ID与目标状态
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(AiProviderStatusBo bo) {
        if (bo == null || bo.getProviderId() == null) {
            throw new ServiceException("供应商ID不能为空");
        }
        AiStatus target = requireStatus(bo.getStatus());
        AiProvider existing = requireProvider(bo.getProviderId());
        if (target == AiStatus.ENABLED && !hasCredential(existing)) {
            throw new ServiceException("供应商尚未配置 API Key，请先保存凭据后再启用");
        }
        if (target == AiStatus.DISABLED) {
            ensureNoSceneDefaultModel(existing.getProviderId());
        }
        if (target.getCode().equals(existing.getStatus())) {
            return;
        }
        LambdaUpdateWrapper<AiProvider> luw = Wrappers.lambdaUpdate();
        luw.eq(AiProvider::getProviderId, existing.getProviderId());
        luw.set(AiProvider::getStatus, target.getCode());
        int rows = baseMapper.update(new AiProvider(), luw);
        if (rows <= 0) {
            throw new ServiceException("供应商不存在或已被删除");
        }
    }

    /**
     * 批量删除供应商（逻辑删除）
     *
     * <p>存在未删除模型引用时拒绝删除；删除时同步清空凭据密文、掩码与密钥版本。</p>
     *
     * @param providerIds 供应商ID集合
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(Collection<Long> providerIds) {
        if (providerIds == null || providerIds.isEmpty()) {
            return;
        }
        List<Long> ids = providerIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return;
        }
        // 1. 存在未删除模型引用时拒绝删除（模型逻辑删除由 MyBatis-Plus 自动过滤 del_flag = '0'）
        Long modelCount = modelMapper.selectCount(Wrappers.<AiModel>lambdaQuery().in(AiModel::getProviderId, ids));
        if (modelCount != null && modelCount > 0) {
            throw new ServiceException("供应商下存在未删除的模型，请先删除或迁移相关模型后再删除供应商");
        }
        // 2. 先清空凭据字段再逻辑删除：逻辑删除后 del_flag='1' 的行不会再被带逻辑删除条件的更新命中
        LambdaUpdateWrapper<AiProvider> luw = Wrappers.lambdaUpdate();
        luw.in(AiProvider::getProviderId, ids);
        luw.set(AiProvider::getCredentialCiphertext, null);
        luw.set(AiProvider::getCredentialHint, "");
        luw.set(AiProvider::getCredentialKeyVersion, null);
        baseMapper.update(new AiProvider(), luw);
        // 3. 逻辑删除供应商
        baseMapper.deleteByIds(ids);
    }

    /**
     * 写入/轮换供应商 API Key（加密存储、只写不读）
     *
     * @param providerId 供应商ID
     * @param apiKey     API Key 明文（仅在服务端加密落库，不返回、不记录日志）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveCredential(Long providerId, String apiKey) {
        if (providerId == null) {
            throw new ServiceException("供应商ID不能为空");
        }
        if (StringUtils.isBlank(apiKey)) {
            throw new ServiceException("API Key 不能为空");
        }
        AiProvider existing = requireProvider(providerId);
        // API Key 去除首尾空白后再加密，避免复制粘贴带入换行/空格
        String normalizedKey = apiKey.trim();
        if (normalizedKey.isEmpty()) {
            throw new ServiceException("API Key 不能为空");
        }
        // 未配置或非法主密钥会在 encrypt 中抛出 ServiceException：此时不写库、不降级明文
        String ciphertext = credentialCipher.encrypt(existing.getProviderId(), normalizedKey);
        String hint = credentialCipher.hint(normalizedKey);
        String keyVersion = credentialCipher.currentKeyVersion();
        LambdaUpdateWrapper<AiProvider> luw = Wrappers.lambdaUpdate();
        luw.eq(AiProvider::getProviderId, existing.getProviderId());
        luw.set(AiProvider::getCredentialCiphertext, ciphertext);
        luw.set(AiProvider::getCredentialHint, hint);
        luw.set(AiProvider::getCredentialKeyVersion, keyVersion);
        int rows = baseMapper.update(new AiProvider(), luw);
        if (rows <= 0) {
            throw new ServiceException("供应商不存在或已被删除");
        }
    }

    /**
     * 清空供应商凭据（仅停用状态允许）
     *
     * @param providerId 供应商ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void clearCredential(Long providerId) {
        if (providerId == null) {
            throw new ServiceException("供应商ID不能为空");
        }
        AiProvider existing = requireProvider(providerId);
        if (AiStatus.ENABLED.getCode().equals(existing.getStatus())) {
            throw new ServiceException("启用中的供应商不能清空凭据，请先停用后再清空");
        }
        LambdaUpdateWrapper<AiProvider> luw = Wrappers.lambdaUpdate();
        luw.eq(AiProvider::getProviderId, existing.getProviderId());
        luw.set(AiProvider::getCredentialCiphertext, null);
        luw.set(AiProvider::getCredentialHint, "");
        luw.set(AiProvider::getCredentialKeyVersion, null);
        int rows = baseMapper.update(new AiProvider(), luw);
        if (rows <= 0) {
            throw new ServiceException("供应商不存在或已被删除");
        }
    }

    /**
     * 将供应商实体转换为视图对象（计算 hasCredential，绝不携带密文）
     *
     * @param entity 供应商实体
     * @return 供应商视图对象；实体为空时返回 null
     */
    private AiProviderVo toVo(AiProvider entity) {
        if (entity == null) {
            return null;
        }
        AiProviderVo vo = MapstructUtils.convert(entity, AiProviderVo.class);
        if (vo == null) {
            return null;
        }
        vo.setHasCredential(hasCredential(entity));
        vo.setCredentialHint(entity.getCredentialHint() == null ? "" : entity.getCredentialHint());
        return vo;
    }

    /**
     * 判断供应商是否已配置凭据
     *
     * @param entity 供应商实体
     * @return 密文非空时为 true
     */
    private boolean hasCredential(AiProvider entity) {
        return StringUtils.isNotBlank(entity.getCredentialCiphertext());
    }

    /**
     * 查询必须存在的供应商（未删除）
     *
     * @param providerId 供应商ID
     * @return 供应商实体
     */
    private AiProvider requireProvider(Long providerId) {
        AiProvider provider = baseMapper.selectById(providerId);
        if (provider == null) {
            throw new ServiceException("供应商不存在或已删除");
        }
        return provider;
    }

    /**
     * 校验供应商下不存在任一场景的默认模型（停用供应商前的约束）
     *
     * @param providerId 供应商ID
     */
    private void ensureNoSceneDefaultModel(Long providerId) {
        List<AiModel> models = modelMapper.selectList(Wrappers.<AiModel>lambdaQuery()
            .select(AiModel::getModelId, AiModel::getModelCode)
            .eq(AiModel::getProviderId, providerId));
        if (models.isEmpty()) {
            return;
        }
        List<Long> modelIds = models.stream().map(AiModel::getModelId).collect(Collectors.toList());
        Long defaultCount = sceneMapper.selectCount(Wrappers.<AiModelScene>lambdaQuery()
            .in(AiModelScene::getModelId, modelIds)
            .eq(AiModelScene::getIsDefault, true));
        if (defaultCount != null && defaultCount > 0) {
            throw new ServiceException("该供应商下存在场景默认模型，请先更换默认模型后再停用");
        }
    }

    /**
     * 校验并规范化必填文本（去除首尾空白）
     *
     * @param value   原始文本
     * @param message 为空时的错误提示
     * @return 去除首尾空白后的文本
     */
    private String requireTrimmed(String value, String message) {
        String trimmed = StringUtils.trimToNull(value);
        if (trimmed == null) {
            throw new ServiceException(message);
        }
        return trimmed;
    }

    /**
     * 校验并规范化供应商协议（P1 仅支持 OPENAI_COMPATIBLE）
     *
     * @param protocol 原始协议编码
     * @return 规范化后的协议编码
     */
    private String normalizeProtocol(String protocol) {
        String trimmed = requireTrimmed(protocol, "供应商协议不能为空");
        if (AiProviderProtocol.ofCode(trimmed) == null) {
            throw new ServiceException("不支持的供应商协议，P1 仅支持 OPENAI_COMPATIBLE");
        }
        return trimmed;
    }

    /**
     * 校验并规范化接口根地址（仅允许 http/https、必须有主机名、禁止 userinfo）
     *
     * @param baseUrl 原始接口根地址
     * @return 去除首尾空白后的接口根地址
     */
    private String normalizeBaseUrl(String baseUrl) {
        String trimmed = requireTrimmed(baseUrl, "接口根地址不能为空");
        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException e) {
            throw new ServiceException("接口根地址格式不正确，请填写 http/https 开头的完整地址");
        }
        String scheme = uri.getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            throw new ServiceException("接口根地址仅支持 http/https 协议");
        }
        if (StringUtils.isBlank(uri.getHost())) {
            throw new ServiceException("接口根地址缺少主机名，请填写 http/https 开头的完整地址");
        }
        if (uri.getRawUserInfo() != null) {
            throw new ServiceException("接口根地址不能包含用户名或密码等认证信息，请改用凭据接口保存 API Key");
        }
        return trimmed;
    }

    /**
     * 校验并规范化协议扩展配置（为空返回 null；非空必须为 JSON 对象）
     *
     * @param configJson 原始扩展配置
     * @return 去除首尾空白后的 JSON 对象字符串或 null
     */
    private String normalizeConfigJson(String configJson) {
        String trimmed = StringUtils.trimToNull(configJson);
        if (trimmed == null) {
            return null;
        }
        if (!JsonUtils.isJsonObject(trimmed)) {
            throw new ServiceException("扩展配置 configJson 必须是合法的 JSON 对象（如 {}）");
        }
        return trimmed;
    }

    /**
     * 规范化显示顺序（为空默认 0，不允许负数）
     *
     * @param sortOrder 原始显示顺序
     * @return 规范化后的显示顺序
     */
    private Integer normalizeSortOrder(Integer sortOrder) {
        if (sortOrder == null) {
            return 0;
        }
        if (sortOrder < 0) {
            throw new ServiceException("显示顺序不能小于0");
        }
        return sortOrder;
    }

    /**
     * 校验供应商目标状态（仅支持 0 启用 / 1 停用）
     *
     * @param status 原始状态值
     * @return 匹配的状态枚举
     */
    private AiStatus requireStatus(String status) {
        AiStatus aiStatus = AiStatus.ofCode(StringUtils.trimToNull(status));
        if (aiStatus == null) {
            throw new ServiceException("供应商状态不合法，仅支持 0（启用）或 1（停用）");
        }
        return aiStatus;
    }
}
