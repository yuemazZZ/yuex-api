package cn.axdxa.common.satoken.utils;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ObjectUtil;
import cn.axdxa.common.core.constant.SystemConstants;
import cn.axdxa.common.core.domain.model.LoginUser;
import cn.axdxa.common.core.enums.UserType;
import cn.axdxa.common.core.service.ConfigService;
import cn.axdxa.common.core.utils.SpringUtils;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;


/**
 * 登录鉴权助手
 * <p>
 * user_type 为 用户类型 同一个用户表 可以有多种用户类型 例如 pc,app
 * deivce 为 设备类型 同一个用户类型 可以有 多种设备类型 例如 web,ios
 * 可以组成 用户类型与设备类型多对多的 权限灵活控制
 * <p>
 * 多用户体系 针对 多种用户类型 但权限控制不一致
 * 可以组成 多用户类型表与多设备类型 分别控制权限
 *
 * @author Lion Li
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class LoginHelper {

    public static final String LOGIN_USER_KEY = "loginUser";
    public static final String USER_KEY = "userId";
    public static final String USER_NAME_KEY = "userName";
    public static final String DEPT_KEY = "deptId";
    public static final String DEPT_NAME_KEY = "deptName";
    public static final String DEPT_CATEGORY_KEY = "deptCategory";
    public static final String CLIENT_KEY = "clientid";

    /**
     * 登录系统 基于 设备类型
     * 针对相同用户体系不同设备
     *
     * @param loginUser 登录用户信息
     * @param model     配置参数
     */
    public static void login(LoginUser loginUser, SaLoginParameter model) {
        model = ObjectUtil.defaultIfNull(model, new SaLoginParameter());
        StpUtil.login(loginUser.getLoginId(),
            model.setExtra(USER_KEY, loginUser.getUserId())
                .setExtra(USER_NAME_KEY, loginUser.getUsername())
                .setExtra(DEPT_KEY, loginUser.getDeptId())
                .setExtra(DEPT_NAME_KEY, loginUser.getDeptName())
                .setExtra(DEPT_CATEGORY_KEY, loginUser.getDeptCategory())
        );
        StpUtil.getTokenSession().set(LOGIN_USER_KEY, loginUser);
    }

    /**
     * 获取用户(多级缓存)
     */
    @SuppressWarnings("unchecked")
    public static <T extends LoginUser> T getLoginUser() {
        SaSession session = StpUtil.getTokenSession();
        if (ObjectUtil.isNull(session)) {
            return null;
        }
        return (T) session.get(LOGIN_USER_KEY);
    }

    /**
     * 获取用户基于token
     */
    @SuppressWarnings("unchecked")
    public static <T extends LoginUser> T getLoginUser(String token) {
        SaSession session = StpUtil.getTokenSessionByToken(token);
        if (ObjectUtil.isNull(session)) {
            return null;
        }
        return (T) session.get(LOGIN_USER_KEY);
    }

    /**
     * 获取用户id
     */
    public static Long getUserId() {
        return Convert.toLong(getExtra(USER_KEY));
    }

    /**
     * 获取用户id
     */
    public static String getUserIdStr() {
        return Convert.toStr(getExtra(USER_KEY));
    }

    /**
     * 获取用户账户
     */
    public static String getUsername() {
        return Convert.toStr(getExtra(USER_NAME_KEY));
    }

    /**
     * 获取部门ID
     */
    public static Long getDeptId() {
        return Convert.toLong(getExtra(DEPT_KEY));
    }

    /**
     * 获取部门名
     */
    public static String getDeptName() {
        return Convert.toStr(getExtra(DEPT_NAME_KEY));
    }

    /**
     * 获取部门类别编码
     */
    public static String getDeptCategory() {
        return Convert.toStr(getExtra(DEPT_CATEGORY_KEY));
    }

    /**
     * 获取当前 Token 的扩展信息
     *
     * @param key 键值
     * @return 对应的扩展数据
     */
    private static Object getExtra(String key) {
        try {
            return StpUtil.getExtra(key);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 获取用户类型
     */
    public static UserType getUserType() {
        String loginType = StpUtil.getLoginIdAsString();
        return UserType.getUserType(loginType);
    }

    /**
     * 当前登录用户是否需要强制修改初始密码
     *
     * <p>登录时会话中打标后，这里还会实时校验开关参数（走 SYS_CONFIG 缓存）：
     * 管理员把开关关闭后，已处于强制态的登录会话立即视为不需要强制，避免被继续锁在改密页。</p>
     *
     * @return true 需要先修改初始密码
     */
    public static boolean isNeedChangePwd() {
        LoginUser loginUser = getLoginUser();
        if (ObjectUtil.isNull(loginUser) || !Boolean.TRUE.equals(loginUser.getNeedChangeInitPwd())) {
            return false;
        }
        ConfigService configService = SpringUtils.getBean(ConfigService.class);
        return Boolean.TRUE.equals(configService.getConfigBool(SystemConstants.CONFIG_KEY_FORCE_CHANGE_INIT_PASSWORD));
    }

    /**
     * 清除当前登录用户的强制修改初始密码标记（改密成功后调用）
     */
    public static void clearNeedChangePwd() {
        LoginUser loginUser = getLoginUser();
        if (ObjectUtil.isNull(loginUser)) {
            return;
        }
        loginUser.setNeedChangeInitPwd(false);
        StpUtil.getTokenSession().set(LOGIN_USER_KEY, loginUser);
    }

    /**
     * 是否为超级管理员
     *
     * <p>按当前登录用户是否持有 {@code superadmin} 角色判定（角色权限快照在登录时写入会话），
     * 不再依赖 {@code user_id = 1} 的硬编码约定；无登录态（定时任务、异步线程等）返回 false。</p>
     *
     * @return 结果
     */
    public static boolean isSuperAdmin() {
        try {
            LoginUser loginUser = getLoginUser();
            if (ObjectUtil.isNull(loginUser) || ObjectUtil.isEmpty(loginUser.getRolePermission())) {
                return false;
            }
            return loginUser.getRolePermission().contains(SystemConstants.SUPER_ADMIN_ROLE_KEY);
        } catch (Exception e) {
            // 非 Web 请求线程没有 Sa-Token 上下文，按非超管处理
            return false;
        }
    }

    /**
     * 检查当前用户是否已登录
     *
     * @return 结果
     */
    public static boolean isLogin() {
        try {
            StpUtil.checkLogin();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

}
