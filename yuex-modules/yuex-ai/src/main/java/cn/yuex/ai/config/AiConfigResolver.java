package cn.yuex.ai.config;

import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.domain.AiConfig;
import cn.yuex.ai.domain.vo.AiStatusVo;
import cn.yuex.ai.service.IAiConfigService;
import cn.yuex.common.core.exception.ServiceException;
import cn.yuex.common.core.service.ConfigService;
import cn.yuex.common.core.utils.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * AI 配置解析器
 *
 * <p>配置来源拆成两处：</p>
 * <ul>
 *     <li>功能总开关 {@code ai.enabled} 在 {@code sys_config}（参数设置页，改动即时生效）；</li>
 *     <li>地址、密钥、模型、提示词、采样与召回参数在 {@code biz_ai_config}（管理端「AI 配置」页），
 *         按场景各配一套，场景未命中时回落到默认配置。</li>
 * </ul>
 *
 * <p>校验放在组装对话之前：未开启、没有启用配置、没填密钥时直接给出可操作的提示，
 * 而不是等到调用模型才报 401。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiConfigResolver {

    private final ConfigService configService;

    private final IAiConfigService aiConfigService;

    /**
     * 读取并校验运行时配置（对话入口调用）
     *
     * @param scene 使用场景
     * @return 运行时配置快照
     */
    public AiRuntimeConfig resolve(String scene) {
        String normalizedScene = normalizeScene(scene);
        if (!Boolean.TRUE.equals(configService.getConfigBool(AiConstants.CONFIG_KEY_ENABLED))) {
            throw new ServiceException("AI 助手未开启，请先在参数设置中开启「{}」",
                AiConstants.CONFIG_KEY_ENABLED);
        }
        AiConfig entity = aiConfigService.selectEnabledByScene(normalizedScene);
        if (entity == null) {
            entity = aiConfigService.selectDefaultConfig();
        }
        if (entity == null) {
            throw new ServiceException("AI 参数未配置，请先在「AI 配置」中添加一条启用的配置");
        }
        AiRuntimeConfig config = build(normalizedScene, entity);
        if (StringUtils.isBlank(config.getApiKey())) {
            throw new ServiceException("AI 密钥未配置，请在「AI 配置」中为「{}」填写密钥", entity.getConfigName());
        }
        return config;
    }

    /**
     * 查询 AI 功能状态（不返回密钥）
     *
     * @return 状态视图对象
     */
    public AiStatusVo status() {
        AiStatusVo status = new AiStatusVo();
        status.setEnabled(Boolean.TRUE.equals(configService.getConfigBool(AiConstants.CONFIG_KEY_ENABLED)));
        AiConfig config = aiConfigService.selectDefaultConfig();
        if (config == null) {
            status.setConfigured(false);
            status.setModel(AiConstants.DEFAULT_MODEL);
            status.setRagEnabled(false);
            status.setHistoryRounds(AiConstants.DEFAULT_HISTORY_ROUNDS);
            return status;
        }
        status.setConfigured(StringUtils.isNotBlank(config.getApiKey()));
        status.setModel(valueOrDefault(config.getModel(), AiConstants.DEFAULT_MODEL));
        status.setRagEnabled(AiConstants.YES.equals(config.getRagEnabled()));
        status.setHistoryRounds(config.getHistoryRounds() == null
            ? AiConstants.DEFAULT_HISTORY_ROUNDS : config.getHistoryRounds());
        return status;
    }

    /**
     * 把配置表实体组装成运行时配置快照
     *
     * @param scene  本次请求的场景
     * @param entity 场景命中的配置
     * @return 运行时配置
     */
    private AiRuntimeConfig build(String scene, AiConfig entity) {
        AiRuntimeConfig config = new AiRuntimeConfig();
        // 场景记请求场景而不是配置行场景：命中默认配置时，后续续聊仍按原场景再匹配
        config.setScene(scene);
        // 去掉末尾斜杠，拼接 /v1/chat/completions 时避免出现双斜杠
        config.setBaseUrl(StringUtils.removeEnd(
            valueOrDefault(entity.getBaseUrl(), AiConstants.DEFAULT_BASE_URL), "/"));
        config.setApiKey(StringUtils.trimToEmpty(entity.getApiKey()));
        config.setModel(valueOrDefault(entity.getModel(), AiConstants.DEFAULT_MODEL));
        config.setSystemPrompt(valueOrDefault(entity.getSystemPrompt(), AiConstants.DEFAULT_SYSTEM_PROMPT));
        config.setTemperature(decimalOrDefault(entity.getTemperature(), AiConstants.DEFAULT_TEMPERATURE));
        config.setMaxTokens(intOrDefault(entity.getMaxTokens(), AiConstants.DEFAULT_MAX_TOKENS));
        config.setHistoryRounds(intOrDefault(entity.getHistoryRounds(), AiConstants.DEFAULT_HISTORY_ROUNDS));
        config.setRequestTimeout(intOrDefault(entity.getRequestTimeout(), AiConstants.DEFAULT_REQUEST_TIMEOUT));
        config.setRagEnabled(AiConstants.YES.equals(entity.getRagEnabled()));
        config.setRagTopK(intOrDefault(entity.getRagTopK(), AiConstants.DEFAULT_RAG_TOP_K));
        config.setRagMinScore(decimalOrDefault(entity.getRagMinScore(), AiConstants.DEFAULT_RAG_MIN_SCORE));
        return config;
    }

    /**
     * 归一化场景标识
     *
     * @param scene 请求场景
     * @return 场景标识
     */
    private String normalizeScene(String scene) {
        return StringUtils.isBlank(scene) ? AiConstants.DEFAULT_SCENE : scene.trim();
    }

    /**
     * 字符串兜底
     *
     * @param value        配置值
     * @param defaultValue 默认值
     * @return 非空配置值
     */
    private String valueOrDefault(String value, String defaultValue) {
        return StringUtils.isBlank(value) ? defaultValue : value.trim();
    }

    /**
     * 整型兜底
     *
     * @param value        配置值
     * @param defaultValue 默认值
     * @return 配置值
     */
    private int intOrDefault(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    /**
     * 小数兜底
     *
     * @param value        配置值
     * @param defaultValue 默认值
     * @return 配置值
     */
    private double decimalOrDefault(BigDecimal value, double defaultValue) {
        return value == null ? defaultValue : value.doubleValue();
    }

}
