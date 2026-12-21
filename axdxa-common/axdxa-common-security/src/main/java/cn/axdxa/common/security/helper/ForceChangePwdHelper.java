package cn.axdxa.common.security.helper;

import cn.axdxa.common.core.constant.HttpStatus;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.ServletUtils;
import cn.axdxa.common.satoken.utils.LoginHelper;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

/**
 * 初始密码强制修改拦截
 *
 * <p>登录时若判定「当前密码 = 系统初始密码」且开关 {@code sys.user.forceChangeInitPwd} 开启，
 * 会在 token 会话中打标记；改密完成前只允许改密 / 获取自身信息 / 退出登录三类接口，
 * 其余接口一律返回业务码 {@link HttpStatus#NEED_CHANGE_INIT_PWD}，防止绕过前端直接调用。</p>
 *
 * @author axdxa
 */
public final class ForceChangePwdHelper {

    /**
     * 强制改密期间仍允许访问的接口前缀（改密所需 + 获取自身信息 + 退出登录 + 前端生成路由）
     */
    private static final List<String> CHANGE_PWD_WHITE_LIST = List.of(
        "/system/user/getInfo",
        "/system/user/profile",
        "/system/menu/getRouters",
        "/auth/logout",
        "/client/system/user/getInfo",
        "/client/system/user/profile",
        "/client/auth/logout"
    );

    private ForceChangePwdHelper() {
    }

    /**
     * 校验当前登录用户是否处于「必须先修改初始密码」状态，命中且不在白名单内时抛出业务异常
     */
    public static void check() {
        // 匿名接口（如 /client/auth/login）没有 token，直接放行，避免读取会话时抛未登录异常
        if (!LoginHelper.isLogin()) {
            return;
        }
        // 是否强制由 LoginHelper 统一判定（含开关实时校验），关闭后立即放行
        if (!LoginHelper.isNeedChangePwd()) {
            return;
        }
        HttpServletRequest request = ServletUtils.getRequest();
        // 去掉 context-path，白名单按应用内路径匹配
        String requestUri = request.getRequestURI().substring(request.getContextPath().length());
        if (CHANGE_PWD_WHITE_LIST.stream().noneMatch(requestUri::startsWith)) {
            throw new ServiceException("您的密码为系统初始密码，请先修改密码后再操作", HttpStatus.NEED_CHANGE_INIT_PWD);
        }
    }
}
