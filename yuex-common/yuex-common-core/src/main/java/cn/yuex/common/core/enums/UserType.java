package cn.yuex.common.core.enums;

import cn.yuex.common.core.utils.StringUtils;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用户类型
 *
 * @author Lion Li
 */
@Getter
@AllArgsConstructor
public enum UserType {

    /**
     * 本企业用户
     */
    SYS_USER("sys_user"),

    /**
     * 散户
     */
    APP_USER("app_user"),

    /**
     * 承包商（负责人账号在承包商审批通过后自动开通，人员账号在承包商人员列表手工开通）
     */
    CONTRACTOR_USER("contractor_user");

    /**
     * 用户类型标识（用于 token、权限识别等）
     */
    private final String userType;

    public static UserType getUserType(String str) {
        for (UserType value : values()) {
            if (StringUtils.contains(str, value.getUserType())) {
                return value;
            }
        }
        throw new RuntimeException("'UserType' not found By " + str);
    }
}
