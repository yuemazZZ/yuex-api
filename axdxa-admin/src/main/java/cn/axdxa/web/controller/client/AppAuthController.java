package cn.axdxa.web.controller.client;

import cn.hutool.core.util.ObjectUtil;
import cn.axdxa.common.core.constant.SystemConstants;
import cn.axdxa.common.core.domain.R;
import cn.axdxa.common.core.domain.model.LoginBody;
import cn.axdxa.common.core.domain.model.RegisterBody;
import cn.axdxa.common.core.enums.UserType;
import cn.axdxa.common.core.utils.DateUtils;
import cn.axdxa.common.core.utils.MessageUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.core.utils.ValidatorUtils;
import cn.axdxa.common.encrypt.annotation.ApiEncrypt;
import cn.axdxa.common.json.utils.JsonUtils;
import cn.axdxa.common.satoken.utils.LoginHelper;
import cn.axdxa.common.sse.dto.SseMessageDto;
import cn.axdxa.common.sse.utils.SseMessageUtils;
import cn.axdxa.system.domain.vo.SysClientVo;
import cn.axdxa.system.service.ISysClientService;
import cn.axdxa.system.service.ISysConfigService;
import cn.axdxa.web.domain.vo.LoginVo;
import cn.axdxa.web.service.IAuthStrategy;
import cn.axdxa.web.service.SysLoginService;
import cn.axdxa.web.service.SysRegisterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Date;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 用户端认证（app_user 和 sys_user 均可登录）
 *
 * @author axdxa
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/client/auth")
public class AppAuthController {

    private final SysLoginService loginService;
    private final SysRegisterService registerService;
    private final ISysConfigService configService;
    private final ISysClientService clientService;
    private final ScheduledExecutorService scheduledExecutorService;

    /**
     * 用户端登录（app_user / sys_user 均可）
     *
     * @param body 登录信息
     * @return 结果（含 userType）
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
            log.info("用户端客户端id: {} 认证类型：{} 异常!", clientId, grantType);
            return R.fail(MessageUtils.message("auth.grant.type.error"));
        } else if (!SystemConstants.NORMAL.equals(client.getStatus())) {
            return R.fail(MessageUtils.message("auth.grant.type.blocked"));
        }
        // 登录（app_user 和 sys_user 均可）
        LoginVo loginVo = IAuthStrategy.login(body, client, grantType);
        loginVo.setUserType(LoginHelper.getLoginUser().getUserType());

        // SSE 欢迎消息
        Long userId = LoginHelper.getUserId();
        scheduledExecutorService.schedule(() -> {
            SseMessageDto dto = new SseMessageDto();
            dto.setMessage(DateUtils.getTodayHour(new Date()) + "好，欢迎登录 Axdxa 用户端");
            dto.setUserIds(List.of(userId));
            SseMessageUtils.publishMessage(dto);
        }, 5, TimeUnit.SECONDS);

        return R.ok(loginVo);
    }

    /**
     * 是否开启用户注册（用户端据此决定是否展示注册入口）
     *
     * @return true 开启，false 关闭
     */
    @GetMapping("/registerEnabled")
    public R<Boolean> registerEnabled() {
        return R.ok(configService.selectRegisterEnabled());
    }

    /**
     * 用户端注册（强制 userType = app_user）
     */
    @ApiEncrypt
    @PostMapping("/register")
    public R<Void> register(@Validated @RequestBody RegisterBody user) {
        if (!configService.selectRegisterEnabled()) {
            return R.fail("当前系统没有开启注册功能！");
        }
        // 用户端注册强制 userType = app_user
        user.setUserType(UserType.APP_USER.getUserType());
        registerService.register(user);
        return R.ok();
    }

    /**
     * 退出登录
     */
    @PostMapping("/logout")
    public R<Void> logout() {
        loginService.logout();
        return R.ok("退出成功");
    }

}
