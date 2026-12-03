package cn.yuex.common.translation.core.impl;

import cn.yuex.common.core.service.UserService;
import cn.yuex.common.translation.annotation.TranslationType;
import cn.yuex.common.translation.constant.TransConstant;
import cn.yuex.common.translation.core.TranslationInterface;
import lombok.AllArgsConstructor;

/**
 * 用户昵称翻译实现
 *
 * @author may
 */
@AllArgsConstructor
@TranslationType(type = TransConstant.USER_ID_TO_NICKNAME)
public class NicknameTranslationImpl implements TranslationInterface<String> {

    private final UserService userService;

    @Override
    public String translation(Object key, String other) {
        if (key instanceof Long id) {
            return userService.selectNicknameById(id);
        } else if (key instanceof String ids) {
            return userService.selectNicknameByIds(ids);
        }
        return null;
    }
}
