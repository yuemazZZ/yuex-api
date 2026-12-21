package cn.axdxa.web.controller.admin;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.ObjectUtil;
import cn.axdxa.common.core.constant.SystemConstants;
import cn.axdxa.common.core.domain.R;
import cn.axdxa.common.core.domain.model.LoginBody;
import cn.axdxa.common.core.domain.model.SocialLoginBody;
import cn.axdxa.common.core.enums.UserType;
import cn.axdxa.common.core.utils.DateUtils;
import cn.axdxa.common.core.utils.MessageUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.core.utils.ValidatorUtils;
import cn.axdxa.common.encrypt.annotation.ApiEncrypt;
import cn.axdxa.common.json.utils.JsonUtils;
import cn.axdxa.common.ratelimiter.annotation.RateLimiter;
import cn.axdxa.common.ratelimiter.enums.LimitType;
import cn.axdxa.common.satoken.utils.LoginHelper;
import cn.axdxa.common.social.config.properties.SocialLoginConfigProperties;
import cn.axdxa.common.social.config.properties.SocialProperties;
import cn.axdxa.common.social.utils.SocialUtils;
import cn.axdxa.common.sse.dto.SseMessageDto;
import cn.axdxa.common.sse.utils.SseMessageUtils;
import cn.axdxa.system.domain.vo.SysClientVo;
import cn.axdxa.system.service.ISysClientService;
import cn.axdxa.system.service.ISysConfigService;
import cn.axdxa.system.service.ISysSocialService;
import cn.axdxa.web.domain.vo.LoginVo;
import cn.axdxa.web.service.IAuthStrategy;
import cn.axdxa.web.service.SysLoginService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.zhyd.oauth.model.AuthResponse;
import me.zhyd.oauth.model.AuthUser;
import me.zhyd.oauth.request.AuthRequest;
import me.zhyd.oauth.utils.AuthStateUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 管理端认证
 *
 * @author Lion Li
 */
@Slf4j
@SaIgnore
@RequiredArgsConstructor
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final SocialProperties socialProperties;
    private final SysLoginService loginService;
    private final ISysConfigService configService;
    private final ISysSocialService socialUserService;
    private final ISysClientService clientService;
    private final ScheduledExecutorService scheduledExecutorService;


    /**
     * 管理端登录方法
     *
     * @param body 登录信息
     * @return 结果
     */
    @ApiEncrypt
    @PostMapping("/login")
    public R<LoginVo> login(@RequestBody String body) {
        LoginBody loginBody = JsonUtils.parseObject(body, LoginBody.class);
        ValidatorUtils.validate(loginBody);
        // 授权类型和客户端id
        String clientId = loginBody.getClientId();
        String grantType = loginBody.getGrantType();
        SysClientVo client = clientService.queryByClientId(clientId);
        // 查询不到 client 或 client 内不包含 grantType
        if (ObjectUtil.isNull(client) || !StringUtils.contains(client.getGrantType(), grantType)) {
            log.info("客户端id: {} 认证类型：{} 异常!.", clientId, grantType);
            return R.fail(MessageUtils.message("auth.grant.type.error"));
        } else if (!SystemConstants.NORMAL.equals(client.getStatus())) {
            return R.fail(MessageUtils.message("auth.grant.type.blocked"));
        }
        // 登录
        LoginVo loginVo = IAuthStrategy.login(body, client, grantType);

        // 管理端登录拦截：app_user 不允许登录管理端
        String userType = LoginHelper.getLoginUser().getUserType();
        if (UserType.APP_USER.getUserType().equals(userType)) {
            StpUtil.logout();
            return R.fail("app_user 用户不允许登录管理端");
        }

        loginVo.setUserType(userType);

        Long userId = LoginHelper.getUserId();
        scheduledExecutorService.schedule(() -> {
            SseMessageDto dto = new SseMessageDto();
            dto.setMessage(DateUtils.getTodayHour(new Date()) + "好，欢迎登录 Axdxa 管理端");
            dto.setUserIds(List.of(userId));
            SseMessageUtils.publishMessage(dto);
        }, 5, TimeUnit.SECONDS);
        return R.ok(loginVo);
    }

    /**
     * 获取跳转URL
     *
     * @param source 登录来源
     * @return 结果
     */
    @GetMapping("/binding/{source}")
    public R<String> authBinding(@PathVariable("source") String source, @RequestParam String domain) {
        SocialLoginConfigProperties obj = socialProperties.getType().get(source);
        if (ObjectUtil.isNull(obj)) {
            return R.fail(source + "平台账号暂不支持");
        }
        AuthRequest authRequest = SocialUtils.getAuthRequest(source, socialProperties);
        Map<String, String> map = new HashMap<>();
        map.put("domain", domain);
        map.put("state", AuthStateUtils.createState());
        String authorizeUrl = authRequest.authorize(Base64.encode(JsonUtils.toJsonString(map), StandardCharsets.UTF_8));
        return R.ok("操作成功", authorizeUrl);
    }

    /**
     * 前端回调绑定授权(需要token)
     *
     * @param loginBody 请求体
     * @return 结果
     */
    @PostMapping("/social/callback")
    public R<Void> socialCallback(@RequestBody SocialLoginBody loginBody) {
        // 校验token
        StpUtil.checkLogin();
        // 获取第三方登录信息
        AuthResponse<AuthUser> response = SocialUtils.loginAuth(
            loginBody.getSource(), loginBody.getSocialCode(),
            loginBody.getSocialState(), socialProperties);
        AuthUser authUserData = response.getData();
        // 判断授权响应是否成功
        if (!response.ok()) {
            return R.fail(response.getMsg());
        }
        loginService.socialRegister(authUserData);
        return R.ok();
    }


    /**
     * 取消授权(需要token)
     *
     * @param socialId socialId
     */
    @DeleteMapping(value = "/unlock/{socialId}")
    public R<Void> unlockSocial(@PathVariable Long socialId) {
        // 校验token
        StpUtil.checkLogin();
        Boolean rows = socialUserService.deleteWithValidById(socialId);
        return rows ? R.ok() : R.fail("取消授权失败");
    }


    /**
     * 退出登录
     */
    @PostMapping("/logout")
    public R<Void> logout() {
        loginService.logout();
        return R.ok("退出成功");
    }

    /**
     * 登录页面租户下拉框（兼容多租户前端）
     */
    @RateLimiter(time = 60, count = 20, limitType = LimitType.IP)
    @GetMapping("/tenant/list")
    public R<TenantListVo> tenantList() {
        return R.ok(TenantListVo.DISABLED_TENANT);
    }

    /**
     * 租户下拉列表
     *
     * @param tenantEnabled 租户开关
     */
    public record TenantListVo(boolean tenantEnabled){

        /**
         * 禁用租户，租户开关响应false（即关闭），让前端关闭租户功能
         */
        public static final TenantListVo DISABLED_TENANT = TenantListVo.of(false);

        public static TenantListVo of(boolean tenantEnabled){
            return new TenantListVo(tenantEnabled);
        }
    }

}
