package cn.yuex.common.translation.core.impl;

import cn.yuex.common.core.service.ConfigTreeService;
import cn.yuex.common.translation.annotation.TranslationType;
import cn.yuex.common.translation.constant.TransConstant;
import cn.yuex.common.translation.core.TranslationInterface;
import lombok.AllArgsConstructor;

/**
 * 多级配置翻译实现（配置键 → 配置全路径名）
 *
 * @author yuex
 */
@AllArgsConstructor
@TranslationType(type = TransConstant.CONFIG_TREE_KEY_TO_NAME)
public class ConfigTreeNameTranslationImpl implements TranslationInterface<String> {

    private final ConfigTreeService configTreeService;

    @Override
    public String translation(Object key, String other) {
        if (key instanceof String keys) {
            return configTreeService.selectConfigTreeNameByKeys(keys);
        }
        return null;
    }
}
