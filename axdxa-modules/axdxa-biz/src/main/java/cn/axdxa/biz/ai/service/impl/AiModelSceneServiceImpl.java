package cn.axdxa.biz.ai.service.impl;

import cn.axdxa.biz.ai.domain.AiModel;
import cn.axdxa.biz.ai.domain.AiModelScene;
import cn.axdxa.biz.ai.domain.AiProvider;
import cn.axdxa.biz.ai.domain.bo.AiModelSceneBo;
import cn.axdxa.biz.ai.domain.vo.AiModelOptionVo;
import cn.axdxa.biz.ai.domain.vo.AiModelSceneItemVo;
import cn.axdxa.biz.ai.domain.vo.AiModelSceneVo;
import cn.axdxa.biz.ai.enums.AiModelType;
import cn.axdxa.biz.ai.enums.AiSceneCode;
import cn.axdxa.biz.ai.enums.AiStatus;
import cn.axdxa.biz.ai.mapper.AiModelMapper;
import cn.axdxa.biz.ai.mapper.AiModelSceneMapper;
import cn.axdxa.biz.ai.mapper.AiProviderMapper;
import cn.axdxa.biz.ai.service.IAiModelSceneService;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.StringUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * AI 模型场景配置 Service 业务层处理
 *
 * @author axdxa
 * @date 2026-12-22
 */
@RequiredArgsConstructor
@Service
public class AiModelSceneServiceImpl implements IAiModelSceneService {

    /**
     * 场景挂载数据访问层（场景保存时物理删除旧行并整体重建）
     */
    private final AiModelSceneMapper baseMapper;

    /**
     * 模型数据访问层
     */
    private final AiModelMapper modelMapper;

    /**
     * 供应商数据访问层
     */
    private final AiProviderMapper providerMapper;

    /**
     * 查询指定场景的配置（已挂载模型、默认模型与可新增候选模型）
     *
     * @param sceneCode 场景编码（须为 AiSceneCode 中的合法编码）
     * @return 场景配置视图
     */
    @Override
    public AiModelSceneVo getSceneConfig(String sceneCode) {
        AiSceneCode scene = requireScene(sceneCode);
        // 1. 读取场景挂载行（按场景内排序升序），场景表无逻辑删除
        List<AiModelScene> rows = baseMapper.selectList(Wrappers.<AiModelScene>lambdaQuery()
            .eq(AiModelScene::getSceneCode, scene.getCode())
            .orderByAsc(AiModelScene::getSortOrder)
            .orderByAsc(AiModelScene::getSceneModelId));
        Set<Long> mountedModelIds = rows.stream()
            .map(AiModelScene::getModelId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
        List<Long> modelIds = rows.stream()
            .map(AiModelScene::getModelId)
            .filter(Objects::nonNull)
            .distinct()
            .collect(Collectors.toList());
        Map<Long, AiModel> modelMap = loadModelMap(modelIds);
        Map<Long, AiProvider> providerMap = loadProviderMapByModels(modelMap.values());
        // 2. 组装已挂载项：包含已停用的模型/供应商，方便管理端展示与移除
        List<AiModelSceneItemVo> items = new ArrayList<>();
        Long defaultModelId = null;
        for (AiModelScene row : rows) {
            AiModel model = modelMap.get(row.getModelId());
            if (model == null) {
                // 异常数据兜底：挂载的模型已不存在时无法展示，跳过该项；默认模型缺失时 defaultModelId 保持为空
                continue;
            }
            boolean isDefault = Boolean.TRUE.equals(row.getIsDefault());
            items.add(buildSceneItem(model, providerMap.get(model.getProviderId()), row.getSortOrder(), isDefault));
            if (isDefault && defaultModelId == null) {
                defaultModelId = model.getModelId();
            }
        }
        AiModelSceneVo result = new AiModelSceneVo();
        result.setSceneCode(scene.getCode());
        result.setSceneName(scene.getInfo());
        result.setDefaultModelId(defaultModelId);
        result.setItems(items);
        // 3. 可新增候选：仅未删除、类型匹配当前场景、模型启用、供应商启用，且尚未挂载到该场景的模型
        result.setAvailableModels(loadAvailableModels(scene, mountedModelIds));
        return result;
    }

    /**
     * 保存指定场景配置（物理删除旧挂载关系后按提交顺序整体重建）
     *
     * @param sceneCode 场景编码（须为 AiSceneCode 中的合法编码）
     * @param bo        默认模型ID与挂载模型ID列表（数组顺序即展示顺序）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveSceneConfig(String sceneCode, AiModelSceneBo bo) {
        AiSceneCode scene = requireScene(sceneCode);
        // 1. 规范化模型ID列表：去空校验、不可重复，保持提交顺序
        List<Long> modelIds = normalizeModelIds(bo == null ? null : bo.getModelIds());
        Long defaultModelId = bo == null ? null : bo.getDefaultModelId();
        if (modelIds.isEmpty()) {
            if (defaultModelId != null) {
                throw new ServiceException("未选择任何模型时不能设置默认模型");
            }
            // 允许清空场景：物理删除旧挂载行
            baseMapper.delete(Wrappers.<AiModelScene>lambdaQuery().eq(AiModelScene::getSceneCode, scene.getCode()));
            return;
        }
        // 2. 校验每个模型均存在（未删除）且类型与当前场景匹配（如 embedding 场景只接受 EMBEDDING）
        Map<Long, AiModel> modelMap = loadModelMap(modelIds);
        List<Long> missingIds = new ArrayList<>();
        for (Long modelId : modelIds) {
            if (!modelMap.containsKey(modelId)) {
                missingIds.add(modelId);
            }
        }
        if (!missingIds.isEmpty()) {
            throw new ServiceException("模型不存在或已删除：" + joinIds(missingIds));
        }
        for (Long modelId : modelIds) {
            AiModel model = modelMap.get(modelId);
            if (AiModelType.ofCode(model.getModelType()) != scene.getModelType()) {
                throw new ServiceException("场景「" + scene.getInfo() + "」仅支持挂载" + scene.getModelType().getInfo()
                    + "（" + scene.getModelType().getCode() + "）：" + model.getModelCode());
            }
        }
        // 3. 默认模型：必填、必须在已选列表中、模型启用且供应商启用（非默认禁用模型允许保留）
        if (defaultModelId == null) {
            throw new ServiceException("请选择场景默认模型");
        }
        AiModel defaultModel = modelMap.get(defaultModelId);
        if (defaultModel == null) {
            throw new ServiceException("默认模型必须在已选择的模型列表中");
        }
        if (!AiStatus.ENABLED.getCode().equals(defaultModel.getStatus())) {
            throw new ServiceException("默认模型必须为启用状态，请先启用模型或更换默认模型");
        }
        AiProvider defaultProvider = providerMapper.selectById(defaultModel.getProviderId());
        if (defaultProvider == null || !AiStatus.ENABLED.getCode().equals(defaultProvider.getStatus())) {
            throw new ServiceException("默认模型所属供应商必须为启用状态，请先启用供应商或更换默认模型");
        }
        // 4. 事务内整体替换：物理删除该场景旧行，再按提交顺序插入新行（is_default 仅默认项为 true）
        baseMapper.delete(Wrappers.<AiModelScene>lambdaQuery().eq(AiModelScene::getSceneCode, scene.getCode()));
        for (int i = 0; i < modelIds.size(); i++) {
            Long modelId = modelIds.get(i);
            AiModelScene row = new AiModelScene();
            row.setSceneCode(scene.getCode());
            row.setModelId(modelId);
            row.setIsDefault(modelId.equals(defaultModelId));
            // 数组顺序即场景内展示顺序，从 0 开始递增
            row.setSortOrder(i);
            baseMapper.insert(row);
        }
    }

    /**
     * 查询客户端可选模型选项（固定 client_chat 场景，仅返回启用模型且供应商启用的 CHAT 模型）
     *
     * @return 模型选项列表（白名单字段，不含 ID、供应商、上游模型、地址、凭据与默认采样参数）；无可用模型时返回空数组
     */
    @Override
    public List<AiModelOptionVo> listClientOptions() {
        // 客户端固定查询 client_chat 场景，不接收任何 scene 参数
        List<AiModelScene> rows = baseMapper.selectList(Wrappers.<AiModelScene>lambdaQuery()
            .eq(AiModelScene::getSceneCode, AiSceneCode.CLIENT_CHAT.getCode())
            .orderByAsc(AiModelScene::getSortOrder)
            .orderByAsc(AiModelScene::getSceneModelId));
        if (rows.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> modelIds = rows.stream()
            .map(AiModelScene::getModelId)
            .filter(Objects::nonNull)
            .distinct()
            .collect(Collectors.toList());
        Map<Long, AiModel> modelMap = loadModelMap(modelIds);
        Map<Long, AiProvider> providerMap = loadProviderMapByModels(modelMap.values());
        List<AiModelOptionVo> options = new ArrayList<>();
        for (AiModelScene row : rows) {
            AiModel model = modelMap.get(row.getModelId());
            if (model == null) {
                continue;
            }
            // 过滤：模型必须为对话模型且启用，供应商必须存在且启用；任一不满足则该选项对客户端不可见
            if (AiModelType.ofCode(model.getModelType()) != AiSceneCode.CLIENT_CHAT.getModelType()) {
                continue;
            }
            if (!AiStatus.ENABLED.getCode().equals(model.getStatus())) {
                continue;
            }
            AiProvider provider = providerMap.get(model.getProviderId());
            if (provider == null || !AiStatus.ENABLED.getCode().equals(provider.getStatus())) {
                continue;
            }
            options.add(buildOption(model, Boolean.TRUE.equals(row.getIsDefault())));
        }
        return options;
    }

    /**
     * 组装场景配置项视图（items 与 availableModels 共用结构）
     *
     * @param model       模型实体（未删除）
     * @param provider    所属供应商实体（可为空，表示供应商已不存在）
     * @param sortOrder   排序值（items 传场景挂载排序，availableModels 传模型自身排序）
     * @param isDefault   是否为场景默认模型
     * @return 场景配置项视图
     */
    private AiModelSceneItemVo buildSceneItem(AiModel model, AiProvider provider, Integer sortOrder, boolean isDefault) {
        AiModelSceneItemVo item = new AiModelSceneItemVo();
        item.setModelId(model.getModelId());
        item.setModelCode(model.getModelCode());
        item.setModelName(model.getModelName());
        item.setProviderId(model.getProviderId());
        if (provider != null) {
            item.setProviderName(provider.getProviderName());
            item.setProviderStatus(provider.getStatus());
        }
        item.setStatus(model.getStatus());
        item.setModelType(model.getModelType());
        item.setSupportsStream(model.getSupportsStream());
        item.setSupportsTool(model.getSupportsTool());
        item.setSupportsVision(model.getSupportsVision());
        item.setSupportsReasoning(model.getSupportsReasoning());
        item.setSupportsWebSearch(model.getSupportsWebSearch());
        item.setContextWindow(model.getContextWindow());
        item.setMaxOutputTokens(model.getMaxOutputTokens());
        item.setDescription(model.getDescription());
        item.setSortOrder(sortOrder);
        item.setIsDefault(isDefault);
        return item;
    }

    /**
     * 加载可新增挂载的候选模型（未删除、类型匹配当前场景、模型启用、供应商启用且尚未挂载到当前场景）
     *
     * @param scene           当前场景（决定允许的模型类型）
     * @param mountedModelIds 当前场景已挂载的模型ID集合
     * @return 候选模型列表（按模型 sort_order 升序、create_time 降序）
     */
    private List<AiModelSceneItemVo> loadAvailableModels(AiSceneCode scene, Set<Long> mountedModelIds) {
        List<AiProvider> enabledProviders = providerMapper.selectList(Wrappers.<AiProvider>lambdaQuery()
            .select(AiProvider::getProviderId, AiProvider::getProviderName, AiProvider::getStatus)
            .eq(AiProvider::getStatus, AiStatus.ENABLED.getCode()));
        if (enabledProviders.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, AiProvider> providerMap = new HashMap<>();
        for (AiProvider provider : enabledProviders) {
            providerMap.put(provider.getProviderId(), provider);
        }
        List<AiModel> models = modelMapper.selectList(Wrappers.<AiModel>lambdaQuery()
            .eq(AiModel::getModelType, scene.getModelType().getCode())
            .eq(AiModel::getStatus, AiStatus.ENABLED.getCode())
            .in(AiModel::getProviderId, providerMap.keySet())
            .orderByAsc(AiModel::getSortOrder)
            .orderByDesc(AiModel::getCreateTime)
            .orderByDesc(AiModel::getModelId));
        List<AiModelSceneItemVo> available = new ArrayList<>();
        for (AiModel model : models) {
            // availableModels 仅提供“可新增”的模型：排除当前场景已挂载项
            if (mountedModelIds != null && mountedModelIds.contains(model.getModelId())) {
                continue;
            }
            // 防御性校验：SQL 已限定 provider_id IN 启用供应商，这里再兜底一次，避免脏数据展示为可选项
            AiProvider provider = providerMap.get(model.getProviderId());
            if (provider == null) {
                continue;
            }
            available.add(buildSceneItem(model, provider, model.getSortOrder(), false));
        }
        return available;
    }

    /**
     * 组装客户端模型选项（仅白名单字段，不包含任何内部标识、供应商信息、地址、凭据或默认采样参数）
     *
     * @param model     模型实体
     * @param isDefault 是否为该场景默认模型
     * @return 客户端模型选项视图
     */
    private AiModelOptionVo buildOption(AiModel model, boolean isDefault) {
        AiModelOptionVo vo = new AiModelOptionVo();
        vo.setModelCode(model.getModelCode());
        vo.setModelName(model.getModelName());
        vo.setDescription(model.getDescription());
        vo.setSupportsStream(model.getSupportsStream());
        vo.setSupportsTool(model.getSupportsTool());
        vo.setSupportsVision(model.getSupportsVision());
        vo.setSupportsReasoning(model.getSupportsReasoning());
        vo.setSupportsWebSearch(model.getSupportsWebSearch());
        vo.setContextWindow(model.getContextWindow());
        vo.setMaxOutputTokens(model.getMaxOutputTokens());
        vo.setIsDefault(isDefault);
        return vo;
    }

    /**
     * 校验并解析场景编码
     *
     * @param sceneCode 场景编码
     * @return 匹配的场景枚举
     */
    private AiSceneCode requireScene(String sceneCode) {
        AiSceneCode scene = AiSceneCode.ofCode(StringUtils.trimToNull(sceneCode));
        if (scene == null) {
            String supported = Arrays.stream(AiSceneCode.values()).map(AiSceneCode::getCode).collect(Collectors.joining("、"));
            throw new ServiceException("未知的 AI 模型场景：" + sceneCode + "，仅支持 " + supported);
        }
        return scene;
    }

    /**
     * 规范化模型ID列表（order 即展示顺序；拒绝空元素与重复ID）
     *
     * @param modelIds 原始模型ID列表
     * @return 去重且保持顺序的模型ID列表
     */
    private List<Long> normalizeModelIds(List<Long> modelIds) {
        if (modelIds == null || modelIds.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> seen = new LinkedHashSet<>();
        for (Long modelId : modelIds) {
            if (modelId == null) {
                throw new ServiceException("模型ID列表不能包含空值");
            }
            if (!seen.add(modelId)) {
                throw new ServiceException("模型列表中存在重复的模型：" + modelId);
            }
        }
        return new ArrayList<>(seen);
    }

    /**
     * 批量加载未删除模型并转为 ID → 实体映射
     *
     * @param modelIds 模型ID集合
     * @return 模型映射（不存在的ID不会出现在映射中）
     */
    private Map<Long, AiModel> loadModelMap(Collection<Long> modelIds) {
        Map<Long, AiModel> map = new HashMap<>();
        if (modelIds == null || modelIds.isEmpty()) {
            return map;
        }
        // 不使用已过时的 selectBatchIds，统一用条件查询（自动追加 del_flag = '0'）
        for (AiModel model : modelMapper.selectList(Wrappers.<AiModel>lambdaQuery().in(AiModel::getModelId, modelIds))) {
            map.put(model.getModelId(), model);
        }
        return map;
    }

    /**
     * 批量加载模型所属的未删除供应商并转为 ID → 实体映射
     *
     * @param models 模型实体集合
     * @return 供应商映射（已删除或不存在的供应商不会出现在映射中）
     */
    private Map<Long, AiProvider> loadProviderMapByModels(Collection<AiModel> models) {
        Set<Long> providerIds = models.stream()
            .map(AiModel::getProviderId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
        Map<Long, AiProvider> map = new HashMap<>();
        if (providerIds.isEmpty()) {
            return map;
        }
        // 不使用已过时的 selectBatchIds，统一用条件查询（自动追加 del_flag = '0'）
        for (AiProvider provider : providerMapper.selectList(Wrappers.<AiProvider>lambdaQuery().in(AiProvider::getProviderId, providerIds))) {
            map.put(provider.getProviderId(), provider);
        }
        return map;
    }

    /**
     * 将模型ID列表拼接为逗号分隔文本（用于错误提示）
     *
     * @param ids 模型ID列表
     * @return 逗号分隔文本
     */
    private String joinIds(List<Long> ids) {
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }
}
