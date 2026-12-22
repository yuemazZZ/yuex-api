package cn.axdxa.biz.ai.service.impl;

import cn.axdxa.biz.ai.domain.AiModel;
import cn.axdxa.biz.ai.domain.AiModelScene;
import cn.axdxa.biz.ai.domain.AiProvider;
import cn.axdxa.biz.ai.domain.dto.AiResolvedModel;
import cn.axdxa.biz.ai.enums.AiModelType;
import cn.axdxa.biz.ai.enums.AiProviderProtocol;
import cn.axdxa.biz.ai.enums.AiSceneCode;
import cn.axdxa.biz.ai.enums.AiStatus;
import cn.axdxa.biz.ai.mapper.AiModelMapper;
import cn.axdxa.biz.ai.mapper.AiModelSceneMapper;
import cn.axdxa.biz.ai.mapper.AiProviderMapper;
import cn.axdxa.biz.ai.service.IAiModelResolver;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.StringUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * AI 模型统一解析器实现
 *
 * <p>解析顺序：显式指定的 modelCode &gt; 会话/Agent 绑定的 modelCode &gt; 场景默认模型。
 * 显式或绑定模型不可用时直接抛错，不自动降级；仅当两者都未提供时才使用场景默认模型。
 * 每次解析均实时校验场景挂载、模型类型/状态与供应商状态，不缓存结果，确保停用/移除后下一轮立即生效。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@RequiredArgsConstructor
@Service
public class AiModelResolverImpl implements IAiModelResolver {

    /**
     * 模型数据访问层
     */
    private final AiModelMapper modelMapper;

    /**
     * 场景挂载数据访问层
     */
    private final AiModelSceneMapper sceneMapper;

    /**
     * 供应商数据访问层
     */
    private final AiProviderMapper providerMapper;

    /**
     * 解析本轮实际使用的模型
     *
     * <p>解析顺序：显式指定的 modelCode &gt; 会话/Agent 绑定的 modelCode &gt; 场景默认模型。
     * 显式或绑定模型不可用时直接抛出 ServiceException，不自动降级到其他模型；
     * 仅当两者都为空时才使用场景默认模型，且默认模型不可用时同样抛出明确错误。</p>
     *
     * @param sceneCode          场景编码（仅支持 client_chat、agent 两个对话场景）
     * @param requestedModelCode 本轮显式指定的模型编码（可为空）
     * @param boundModelCode     会话/Agent 当前绑定的模型编码（可为空）
     * @return 解析后的可用模型（含供应商协议/地址/上游模型与能力、默认参数，不含任何密钥或密文）
     */
    @Override
    public AiResolvedModel resolve(String sceneCode, String requestedModelCode, String boundModelCode) {
        AiSceneCode scene = requireScene(sceneCode);
        String requested = StringUtils.trimToNull(requestedModelCode);
        String bound = StringUtils.trimToNull(boundModelCode);
        AiModel model;
        AiProvider provider;
        if (requested != null) {
            // 1. 显式指定优先；不可用时直接失败，不回退到绑定模型或场景默认
            model = requireModelByCode(requested, "显式指定的模型");
            provider = requireAvailable(scene, model, "显式指定的模型", "，请重新选择可用模型");
        } else if (bound != null) {
            // 2. 无显式指定时使用会话/Agent 绑定模型；不可用时直接失败，不回退到场景默认
            model = requireModelByCode(bound, "会话绑定的模型");
            provider = requireAvailable(scene, model, "会话绑定的模型", "，请重新选择可用模型");
        } else {
            // 3. 仅当既无显式指定也无绑定模型时使用场景默认模型；默认不可用时不降级为其他模型
            model = requireSceneDefaultModel(scene);
            provider = requireAvailable(scene, model, "默认模型", "，请联系管理员重新配置默认模型");
        }
        return buildResolved(scene, model, provider);
    }

    /**
     * 按模型编码查询未删除模型
     *
     * @param modelCode 模型编码
     * @param label     模型来源描述（用于错误提示）
     * @return 模型实体
     */
    private AiModel requireModelByCode(String modelCode, String label) {
        // MyBatis-Plus 逻辑删除会自动追加 del_flag = '0'，已删除模型视为不存在
        AiModel model = modelMapper.selectOne(Wrappers.<AiModel>lambdaQuery().eq(AiModel::getModelCode, modelCode));
        if (model == null) {
            throw new ServiceException(label + "[" + modelCode + "]不存在或已删除，请重新选择可用模型");
        }
        return model;
    }

    /**
     * 读取场景默认模型（不存在默认配置或默认模型已被删除时抛错）
     *
     * @param scene 场景枚举
     * @return 场景默认模型实体
     */
    private AiModel requireSceneDefaultModel(AiSceneCode scene) {
        AiModelScene defaultRow = sceneMapper.selectOne(Wrappers.<AiModelScene>lambdaQuery()
            .eq(AiModelScene::getSceneCode, scene.getCode())
            .eq(AiModelScene::getIsDefault, true)
            .orderByAsc(AiModelScene::getSortOrder)
            .orderByAsc(AiModelScene::getSceneModelId)
            .last("limit 1"));
        if (defaultRow == null) {
            throw new ServiceException("场景[" + scene.getCode() + "]未配置默认模型，请联系管理员配置");
        }
        AiModel model = modelMapper.selectById(defaultRow.getModelId());
        if (model == null) {
            throw new ServiceException("场景[" + scene.getCode() + "]的默认模型不存在或已删除，请联系管理员重新配置默认模型");
        }
        return model;
    }

    /**
     * 校验模型在指定场景下可用（场景挂载、CHAT 类型、模型启用、供应商存在/启用/协议受支持）
     *
     * @param scene    场景枚举
     * @param model    待校验模型
     * @param label    模型来源描述（用于错误提示）
     * @param guidance 失败后的操作指引（用于错误提示）
     * @return 校验通过的供应商实体
     */
    private AiProvider requireAvailable(AiSceneCode scene, AiModel model, String label, String guidance) {
        // 1. 必须已挂载到当前场景
        Long mounted = sceneMapper.selectCount(Wrappers.<AiModelScene>lambdaQuery()
            .eq(AiModelScene::getSceneCode, scene.getCode())
            .eq(AiModelScene::getModelId, model.getModelId()));
        if (mounted == null || mounted == 0) {
            throw new ServiceException(label + "[" + model.getModelCode() + "]未挂载到场景[" + scene.getCode() + "]" + guidance);
        }
        // 2. 仅 CHAT 类型可用于对话/Agent
        if (AiModelType.ofCode(model.getModelType()) != AiModelType.CHAT) {
            throw new ServiceException(label + "[" + model.getModelCode() + "]不是对话模型（CHAT），无法使用" + guidance);
        }
        // 3. 模型必须启用
        if (!AiStatus.ENABLED.getCode().equals(model.getStatus())) {
            throw new ServiceException(label + "[" + model.getModelCode() + "]已停用" + guidance);
        }
        // 4. 供应商必须存在且启用
        AiProvider provider = model.getProviderId() == null ? null : providerMapper.selectById(model.getProviderId());
        if (provider == null) {
            throw new ServiceException(label + "[" + model.getModelCode() + "]所属供应商不存在或已删除" + guidance);
        }
        if (!AiStatus.ENABLED.getCode().equals(provider.getStatus())) {
            throw new ServiceException(label + "[" + model.getModelCode() + "]所属供应商已停用" + guidance);
        }
        // 5. 供应商协议必须在当前支持范围内，避免 P2 适配层拿到无法识别的协议
        if (AiProviderProtocol.ofCode(provider.getProtocol()) == null) {
            throw new ServiceException(label + "[" + model.getModelCode() + "]所属供应商协议不受支持" + guidance);
        }
        return provider;
    }

    /**
     * 组装解析结果 DTO（不包含任何密钥或密文）
     *
     * @param scene    场景枚举
     * @param model    已校验可用的模型
     * @param provider 已校验可用的供应商
     * @return 解析结果
     */
    private AiResolvedModel buildResolved(AiSceneCode scene, AiModel model, AiProvider provider) {
        return AiResolvedModel.builder()
            .sceneCode(scene.getCode())
            .modelId(model.getModelId())
            .modelCode(model.getModelCode())
            .modelName(model.getModelName())
            .providerId(provider.getProviderId())
            .providerName(provider.getProviderName())
            .protocol(provider.getProtocol())
            .baseUrl(provider.getBaseUrl())
            .upstreamModel(model.getUpstreamModel())
            .modelType(model.getModelType())
            .supportsStream(model.getSupportsStream())
            .supportsTool(model.getSupportsTool())
            .supportsVision(model.getSupportsVision())
            .supportsReasoning(model.getSupportsReasoning())
            .supportsWebSearch(model.getSupportsWebSearch())
            .contextWindow(model.getContextWindow())
            .maxOutputTokens(model.getMaxOutputTokens())
            .defaultTemperature(model.getDefaultTemperature())
            .defaultTopP(model.getDefaultTopP())
            .defaultContextRounds(model.getDefaultContextRounds())
            .build();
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
            throw new ServiceException("未知的 AI 模型场景：" + sceneCode + "，仅支持 client_chat、agent");
        }
        // 统一解析器只服务于对话 / Agent 调用；向量化、重排序、图像生成场景由后续对应能力单独解析
        if (scene.getModelType() != AiModelType.CHAT) {
            throw new ServiceException("对话模型解析仅支持 client_chat、agent 场景，不支持：" + scene.getCode());
        }
        return scene;
    }
}
