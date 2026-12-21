package cn.axdxa.common.translation.core.impl;

import cn.hutool.core.convert.Convert;
import cn.axdxa.common.core.service.UserService;
import cn.axdxa.common.translation.annotation.TranslationType;
import cn.axdxa.common.translation.constant.TransConstant;
import cn.axdxa.common.translation.core.TranslationInterface;
import lombok.AllArgsConstructor;

/**
 * 用户名翻译实现
 *
 * @author Lion Li
 */
@AllArgsConstructor
@TranslationType(type = TransConstant.USER_ID_TO_NAME)
public class UserNameTranslationImpl implements TranslationInterface<String> {

    private final UserService userService;

    @Override
    public String translation(Object key, String other) {
        return userService.selectUserNameById(Convert.toLong(key));
    }
}
