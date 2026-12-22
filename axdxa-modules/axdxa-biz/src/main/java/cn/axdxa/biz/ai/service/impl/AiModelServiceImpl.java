package cn.axdxa.biz.ai.service.impl;

import cn.axdxa.biz.ai.domain.AiModel;
import cn.axdxa.biz.ai.domain.AiModelScene;
import cn.axdxa.biz.ai.domain.AiProvider;
import cn.axdxa.biz.ai.domain.bo.AiModelBo;
import cn.axdxa.biz.ai.domain.bo.AiModelStatusBo;
import cn.axdxa.biz.ai.domain.vo.AiModelVo;
import cn.axdxa.biz.ai.enums.AiModelType;
import cn.axdxa.biz.ai.enums.AiStatus;
import cn.axdxa.biz.ai.mapper.AiModelMapper;
import cn.axdxa.biz.ai.mapper.AiModelSceneMapper;
import cn.axdxa.biz.ai.mapper.AiProviderMapper;
import cn.axdxa.biz.ai.service.IAiModelService;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.MapstructUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * AI 模型定义 Service 业务层处理
 *
 * @author axdxa
 * @date 2026-12-22
 */
@RequiredArgsConstructor
@Service
public class AiModelServiceImpl implements IAiModelService {

    /**
     * 模型编码校验正则：小写字母/数字/-/_，以字母或数字开头，长度 2~64
     */
    private static final Pattern MODEL_CODE_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9_-]{1,63}$");

    /**
     * 默认温度下限
     */
    private static final BigDecimal TEMPERATURE_MIN = new BigDecimal("0");

    /**
     * 默认温度上限
     */
    private static final BigDecimal TEMPERATURE_MAX = new BigDecimal("2");

    /**
     * 默认温度最大小数位数
     */
    private static final int TEMPERATURE_MAX_SCALE = 2;

    /**
     * 默认 top_p 下限
     */
    private static final BigDecimal TOP_P_MIN = new BigDecimal("0");

    /**
     * 默认 top_p 上限
     */
    private static final BigDecimal TOP_P_MAX = new BigDecimal("1");

    /**
     * 默认 top_p 最大小数位数
     */
    private static final int TOP_P_MAX_SCALE = 3;

    /**
     * 模型数据访问层
     */
    private final AiModelMapper baseMapper;

    /**
     * 供应商数据访问层（校验供应商存在、补齐列表展示的供应商信息）
     */
    private final AiProviderMapper providerMapper;

    /**
     * 场景挂载数据访问层（删除/停用/变更默认模型前校验引用）
     */
    private final AiModelSceneMapper sceneMapper;

    /**
     * 分页查询模型列表（按 sort_order 升序、create_time 降序，并补齐供应商名称/状态）
     *
     * @param bo        查询条件（modelName/modelCode 模糊，providerId/modelType/status 精确）
     * @param pageQuery 分页参数
     * @return 模型分页列表（不含凭据信息）
     */
    @Override
    public TableDataInfo<AiModelVo> queryPageList(AiModelBo bo, PageQuery pageQuery) {
        AiModelBo query = bo == null ? new AiModelBo() : bo;
        LambdaQueryWrapper<AiModel> lqw = Wrappers.lambdaQuery();
        lqw.like(StringUtils.isNotBlank(query.getModelName()), AiModel::getModelName, StringUtils.trim(query.getModelName()));
        lqw.like(StringUtils.isNotBlank(query.getModelCode()), AiModel::getModelCode, StringUtils.trim(query.getModelCode()));
        lqw.eq(query.getProviderId() != null, AiModel::getProviderId, query.getProviderId());
        lqw.eq(StringUtils.isNotBlank(query.getModelType()), AiModel::getModelType, StringUtils.trim(query.getModelType()));
        lqw.eq(StringUtils.isNotBlank(query.getStatus()), AiModel::getStatus, StringUtils.trim(query.getStatus()));
        lqw.orderByAsc(AiModel::getSortOrder)
            .orderByDesc(AiModel::getCreateTime)
            .orderByDesc(AiModel::getModelId);
        // 逻辑删除由 MyBatis-Plus 自动追加 del_flag = '0'
        Page<AiModel> entityPage = baseMapper.selectPage(pageQuery.build(), lqw);
        List<AiModelVo> voList = toVoList(entityPage.getRecords());
        Page<AiModelVo> voPage = new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        voPage.setRecords(voList);
        return TableDataInfo.build(voPage);
    }

    /**
     * 查询模型详情（补齐供应商名称/状态）
     *
     * @param modelId 模型ID
     * @return 模型详情；不存在或已删除时返回 null
     */
    @Override
    public AiModelVo queryById(Long modelId) {
        if (modelId == null) {
            return null;
        }
        AiModel model = baseMapper.selectById(modelId);
        if (model == null) {
            return null;
        }
        List<AiModelVo> list = toVoList(List.of(model));
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 新增模型定义
     *
     * @param bo 模型定义（modelCode 必填、全局唯一；modelType 为空默认 CHAT；status 为空默认启用）
     * @return 新增的模型ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insertByBo(AiModelBo bo) {
        if (bo == null) {
            throw new ServiceException("模型信息不能为空");
        }
        // 1. 模型编码：必填、格式合法、全局唯一（含已逻辑删除记录占用的编码，由数据库唯一索引兜底）
        String modelCode = normalizeModelCodeForAdd(bo.getModelCode());
        checkModelCodeUnique(modelCode);
        // 2. 状态：新增为空默认启用
        String status = resolveStatus(bo.getStatus(), AiStatus.ENABLED.getCode());
        // 3. 供应商必须存在（不要求已启用，允许先配置模型、后启用供应商）
        AiProvider provider = requireProvider(bo.getProviderId());
        // 4. 校验并组装可编辑字段
        AiModel entity = new AiModel();
        entity.setModelCode(modelCode);
        applyEditableFields(entity, bo, provider);
        entity.setStatus(status);
        entity.setDelFlag("0");
        try {
            baseMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            // 唯一索引兜底：已逻辑删除模型占用的编码不可复用，以及并发新增同一编码的场景
            throw new ServiceException("模型编码已存在（已删除模型使用过的编码不可复用），请更换其他模型编码");
        }
        return entity.getModelId();
    }

    /**
     * 修改模型定义（modelCode 不可修改；modelType、status 为空时保留原值）
     *
     * @param bo 模型定义（必须包含 modelId）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateByBo(AiModelBo bo) {
        if (bo == null || bo.getModelId() == null) {
            throw new ServiceException("模型ID不能为空");
        }
        AiModel existing = requireModel(bo.getModelId());
        // 1. 模型编码创建后不可修改；未传（null）视为保留原编码
        if (bo.getModelCode() != null && !existing.getModelCode().equals(bo.getModelCode())) {
            throw new ServiceException("模型编码创建后不可修改");
        }
        // 2. 状态为空保留原值，非空必须合法
        String targetStatus = resolveStatus(bo.getStatus(), existing.getStatus());
        // 3. 目标供应商必须存在（不要求已启用）
        AiProvider targetProvider = requireProvider(bo.getProviderId());
        // 4. 校验并组装待更新字段；编辑接口未传模型类型时保留原类型，避免非 CHAT 模型被误改回 CHAT
        if (StringUtils.isBlank(bo.getModelType())) {
            bo.setModelType(existing.getModelType());
        }
        AiModel update = new AiModel();
        applyEditableFields(update, bo, targetProvider);
        update.setStatus(targetStatus);
        // 场景只接受与用途匹配的模型类型；已挂载模型不能直接改类型（包括 CHAT → 非 CHAT，或反向）
        if (!Objects.equals(existing.getModelType(), update.getModelType()) && isSceneMounted(existing.getModelId())) {
            throw new ServiceException("模型已被场景挂载，请先从场景中移除后再修改模型类型");
        }
        // 5. 默认模型约束：默认模型必须保持启用且所属供应商可用，变更前须先更换默认模型
        if (isSceneDefault(existing.getModelId())) {
            if (!AiStatus.ENABLED.getCode().equals(targetStatus)) {
                throw new ServiceException("该模型是场景默认模型，请先更换默认模型后再停用");
            }
            if (!AiStatus.ENABLED.getCode().equals(targetProvider.getStatus())) {
                throw new ServiceException("该模型是场景默认模型，所属供应商必须为启用状态，请先更换默认模型");
            }
        }
        // 6. 显式 set 全部可编辑字段（含允许清空为 NULL 的默认参数与说明）；不修改 modelCode
        LambdaUpdateWrapper<AiModel> luw = Wrappers.lambdaUpdate();
        luw.eq(AiModel::getModelId, existing.getModelId());
        luw.set(AiModel::getModelName, update.getModelName());
        luw.set(AiModel::getProviderId, update.getProviderId());
        luw.set(AiModel::getUpstreamModel, update.getUpstreamModel());
        luw.set(AiModel::getModelType, update.getModelType());
        luw.set(AiModel::getSupportsStream, update.getSupportsStream());
        luw.set(AiModel::getSupportsTool, update.getSupportsTool());
        luw.set(AiModel::getSupportsVision, update.getSupportsVision());
        luw.set(AiModel::getSupportsReasoning, update.getSupportsReasoning());
        luw.set(AiModel::getSupportsWebSearch, update.getSupportsWebSearch());
        luw.set(AiModel::getContextWindow, update.getContextWindow());
        luw.set(AiModel::getMaxOutputTokens, update.getMaxOutputTokens());
        luw.set(AiModel::getDefaultTemperature, update.getDefaultTemperature());
        luw.set(AiModel::getDefaultTopP, update.getDefaultTopP());
        luw.set(AiModel::getDefaultContextRounds, update.getDefaultContextRounds());
        luw.set(AiModel::getDescription, update.getDescription());
        luw.set(AiModel::getStatus, targetStatus);
        luw.set(AiModel::getSortOrder, update.getSortOrder());
        // 传入空实体用于触发 updateBy/updateTime 自动填充
        int rows = baseMapper.update(new AiModel(), luw);
        if (rows <= 0) {
            throw new ServiceException("模型不存在或已被删除");
        }
    }

    /**
     * 启用/停用模型
     *
     * <p>停用前该模型不能是任一场景的默认模型；启用不强制要求供应商已启用。</p>
     *
     * @param bo 模型ID与目标状态
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(AiModelStatusBo bo) {
        if (bo == null || bo.getModelId() == null) {
            throw new ServiceException("模型ID不能为空");
        }
        if (StringUtils.isBlank(bo.getStatus())) {
            throw new ServiceException("状态不能为空");
        }
        String targetStatus = resolveStatus(bo.getStatus(), null);
        AiModel existing = requireModel(bo.getModelId());
        if (AiStatus.DISABLED.getCode().equals(targetStatus) && isSceneDefault(existing.getModelId())) {
            throw new ServiceException("该模型是场景默认模型，请先更换默认模型后再停用");
        }
        if (targetStatus.equals(existing.getStatus())) {
            return;
        }
        LambdaUpdateWrapper<AiModel> luw = Wrappers.lambdaUpdate();
        luw.eq(AiModel::getModelId, existing.getModelId());
        luw.set(AiModel::getStatus, targetStatus);
        int rows = baseMapper.update(new AiModel(), luw);
        if (rows <= 0) {
            throw new ServiceException("模型不存在或已被删除");
        }
    }

    /**
     * 批量删除模型（逻辑删除）
     *
     * <p>存在场景挂载引用（含非默认项）时拒绝删除。</p>
     *
     * @param modelIds 模型ID集合
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(Collection<Long> modelIds) {
        if (modelIds == null || modelIds.isEmpty()) {
            return;
        }
        List<Long> ids = modelIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return;
        }
        // 任一场景挂载（含非默认）都拒绝删除；需先在场景配置中移除
        Long mountCount = sceneMapper.selectCount(Wrappers.<AiModelScene>lambdaQuery().in(AiModelScene::getModelId, ids));
        if (mountCount != null && mountCount > 0) {
            throw new ServiceException("模型已被场景挂载，请先从场景中移除后再删除");
        }
        baseMapper.deleteByIds(ids);
    }

    /**
     * 将模型实体列表转换为视图对象列表，并按供应商补齐名称与状态
     *
     * @param models 模型实体列表
     * @return 模型视图对象列表（不含凭据信息）
     */
    private List<AiModelVo> toVoList(List<AiModel> models) {
        if (models == null || models.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> providerIds = models.stream()
            .map(AiModel::getProviderId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
        Map<Long, AiProvider> providerMap = new HashMap<>();
        if (!providerIds.isEmpty()) {
            // 不使用已过时的 selectBatchIds，统一用条件查询（自动追加 del_flag = '0'）
            for (AiProvider provider : providerMapper.selectList(Wrappers.<AiProvider>lambdaQuery()
                .in(AiProvider::getProviderId, providerIds))) {
                providerMap.put(provider.getProviderId(), provider);
            }
        }
        List<AiModelVo> result = new ArrayList<>(models.size());
        for (AiModel model : models) {
            AiModelVo vo = MapstructUtils.convert(model, AiModelVo.class);
            if (vo == null) {
                continue;
            }
            AiProvider provider = providerMap.get(model.getProviderId());
            if (provider != null) {
                vo.setProviderName(provider.getProviderName());
                vo.setProviderStatus(provider.getStatus());
            }
            result.add(vo);
        }
        return result;
    }

    /**
     * 校验并组装模型的可编辑字段（新增/修改共用；不含 modelCode 与 status）
     *
     * @param entity   待填充的模型实体
     * @param bo       模型入参
     * @param provider 已校验存在的目标供应商
     */
    private void applyEditableFields(AiModel entity, AiModelBo bo, AiProvider provider) {
        entity.setModelName(requireTrimmed(bo.getModelName(), "模型名称不能为空"));
        entity.setProviderId(provider.getProviderId());
        entity.setUpstreamModel(requireTrimmed(bo.getUpstreamModel(), "上游模型标识不能为空"));
        entity.setModelType(resolveModelType(bo.getModelType()));
        Integer contextWindow = bo.getContextWindow();
        Integer maxOutputTokens = bo.getMaxOutputTokens();
        if (contextWindow == null || contextWindow < 1) {
            throw new ServiceException("上下文窗口必须为大于0的整数");
        }
        if (maxOutputTokens == null || maxOutputTokens < 1) {
            throw new ServiceException("最大输出 Token 数必须为大于0的整数");
        }
        if (maxOutputTokens > contextWindow) {
            throw new ServiceException("最大输出 Token 数不能大于上下文窗口");
        }
        entity.setContextWindow(contextWindow);
        entity.setMaxOutputTokens(maxOutputTokens);
        validateDecimalRange(bo.getDefaultTemperature(), TEMPERATURE_MIN, TEMPERATURE_MAX, TEMPERATURE_MAX_SCALE, "默认温度");
        validateDecimalRange(bo.getDefaultTopP(), TOP_P_MIN, TOP_P_MAX, TOP_P_MAX_SCALE, "默认 top_p");
        entity.setDefaultTemperature(bo.getDefaultTemperature());
        entity.setDefaultTopP(bo.getDefaultTopP());
        Integer rounds = bo.getDefaultContextRounds();
        if (rounds != null && rounds < 1) {
            throw new ServiceException("默认携带历史轮数必须为大于0的整数");
        }
        entity.setDefaultContextRounds(rounds);
        entity.setDescription(StringUtils.trimToNull(bo.getDescription()));
        // 能力布尔值：前端全量传，后端仍对 null 做安全默认（流式默认支持，其余默认不支持）
        entity.setSupportsStream(bo.getSupportsStream() == null ? Boolean.TRUE : bo.getSupportsStream());
        entity.setSupportsTool(bo.getSupportsTool() == null ? Boolean.FALSE : bo.getSupportsTool());
        entity.setSupportsVision(bo.getSupportsVision() == null ? Boolean.FALSE : bo.getSupportsVision());
        entity.setSupportsReasoning(bo.getSupportsReasoning() == null ? Boolean.FALSE : bo.getSupportsReasoning());
        entity.setSupportsWebSearch(bo.getSupportsWebSearch() == null ? Boolean.FALSE : bo.getSupportsWebSearch());
        Integer sortOrder = bo.getSortOrder();
        if (sortOrder == null) {
            sortOrder = 0;
        }
        if (sortOrder < 0) {
            throw new ServiceException("显示顺序不能小于0");
        }
        entity.setSortOrder(sortOrder);
        // 非对话模型（向量/排序/图像）不参与对话，清空仅对对话模型有意义的开关与采样默认参数，保证数据语义一致
        if (!AiModelType.CHAT.getCode().equals(entity.getModelType())) {
            entity.setSupportsStream(Boolean.FALSE);
            entity.setSupportsTool(Boolean.FALSE);
            entity.setSupportsVision(Boolean.FALSE);
            entity.setSupportsReasoning(Boolean.FALSE);
            entity.setSupportsWebSearch(Boolean.FALSE);
            entity.setDefaultTemperature(null);
            entity.setDefaultTopP(null);
            entity.setDefaultContextRounds(null);
        }
    }

    /**
     * 校验并规范化新增时的模型编码
     *
     * @param modelCode 原始模型编码
     * @return 去除首尾空白后的合法模型编码
     */
    private String normalizeModelCodeForAdd(String modelCode) {
        String trimmed = StringUtils.trimToNull(modelCode);
        if (trimmed == null) {
            throw new ServiceException("模型编码不能为空");
        }
        if (!MODEL_CODE_PATTERN.matcher(trimmed).matches()) {
            throw new ServiceException("模型编码只能包含小写字母、数字、中划线和下划线，且需以字母或数字开头，长度2~64位");
        }
        return trimmed;
    }

    /**
     * 校验模型编码在未删除记录中全局唯一
     *
     * @param modelCode 模型编码
     */
    private void checkModelCodeUnique(String modelCode) {
        Long count = baseMapper.selectCount(Wrappers.<AiModel>lambdaQuery().eq(AiModel::getModelCode, modelCode));
        if (count != null && count > 0) {
            throw new ServiceException("模型编码已存在，请更换其他模型编码");
        }
    }

    /**
     * 校验并规范化模型类型（为空默认 CHAT；支持 CHAT / EMBEDDING / RERANK / IMAGE）
     *
     * @param modelType 原始模型类型
     * @return 规范化后的模型类型编码
     */
    private String resolveModelType(String modelType) {
        String trimmed = StringUtils.trimToNull(modelType);
        if (trimmed == null) {
            return AiModelType.CHAT.getCode();
        }
        if (AiModelType.ofCode(trimmed) == null) {
            throw new ServiceException("模型类型不合法，仅支持 CHAT（对话模型）、EMBEDDING（向量模型）、RERANK（排序模型）、IMAGE（图像模型）");
        }
        return trimmed;
    }

    /**
     * 校验并解析目标状态（为空时返回 defaultStatus）
     *
     * @param status        原始状态值
     * @param defaultStatus 为空时的默认状态（可为 null）
     * @return 规范化后的状态编码
     */
    private String resolveStatus(String status, String defaultStatus) {
        String trimmed = StringUtils.trimToNull(status);
        if (trimmed == null) {
            return defaultStatus;
        }
        AiStatus aiStatus = AiStatus.ofCode(trimmed);
        if (aiStatus == null) {
            throw new ServiceException("模型状态不合法，仅支持 0（启用）或 1（停用）");
        }
        return aiStatus.getCode();
    }

    /**
     * 校验 BigDecimal 默认参数的取值范围与小数位数
     *
     * @param value    待校验值（可为空）
     * @param min      最小值（含）
     * @param max      最大值（含）
     * @param maxScale 允许的最大小数位数
     * @param label    参数中文名（用于错误提示）
     */
    private void validateDecimalRange(BigDecimal value, BigDecimal min, BigDecimal max, int maxScale, String label) {
        if (value == null) {
            return;
        }
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new ServiceException(label + "必须在 " + min.toPlainString() + "~" + max.toPlainString() + " 之间");
        }
        if (value.scale() > maxScale) {
            throw new ServiceException(label + "最多保留" + maxScale + "位小数");
        }
    }

    /**
     * 查询必须存在的供应商（未删除，不要求启用）
     *
     * @param providerId 供应商ID
     * @return 供应商实体
     */
    private AiProvider requireProvider(Long providerId) {
        if (providerId == null) {
            throw new ServiceException("所属供应商ID不能为空");
        }
        AiProvider provider = providerMapper.selectById(providerId);
        if (provider == null) {
            throw new ServiceException("所属供应商不存在或已删除");
        }
        return provider;
    }

    /**
     * 查询必须存在的模型（未删除）
     *
     * @param modelId 模型ID
     * @return 模型实体
     */
    private AiModel requireModel(Long modelId) {
        AiModel model = baseMapper.selectById(modelId);
        if (model == null) {
            throw new ServiceException("模型不存在或已删除");
        }
        return model;
    }

    /**
     * 判断模型是否为任一场景的默认模型
     *
     * @param modelId 模型ID
     * @return 存在任一场景默认挂载时为 true
     */
    private boolean isSceneDefault(Long modelId) {
        Long count = sceneMapper.selectCount(Wrappers.<AiModelScene>lambdaQuery()
            .eq(AiModelScene::getModelId, modelId)
            .eq(AiModelScene::getIsDefault, true));
        return count != null && count > 0;
    }

    /**
     * 判断模型是否被任一场景挂载（含非默认项）
     *
     * @param modelId 模型ID
     * @return 存在场景挂载时为 true
     */
    private boolean isSceneMounted(Long modelId) {
        Long count = sceneMapper.selectCount(Wrappers.<AiModelScene>lambdaQuery()
            .eq(AiModelScene::getModelId, modelId));
        return count != null && count > 0;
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
}
