package cn.axdxa.common.translation.core.impl;

import cn.axdxa.common.core.service.UserService;
import cn.axdxa.common.translation.annotation.TranslationType;
import cn.axdxa.common.translation.constant.TransConstant;
import cn.axdxa.common.translation.core.TranslationInterface;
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
