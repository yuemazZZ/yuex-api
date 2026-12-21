package cn.axdxa.web.service;

import cn.hutool.crypto.digest.BCrypt;
import cn.axdxa.common.core.constant.Constants;
import cn.axdxa.common.core.constant.GlobalConstants;
import cn.axdxa.common.core.domain.model.RegisterBody;
import cn.axdxa.common.core.enums.UserType;
import cn.axdxa.common.core.exception.user.CaptchaException;
import cn.axdxa.common.core.exception.user.CaptchaExpireException;
import cn.axdxa.common.core.exception.user.UserException;
import cn.axdxa.common.core.utils.MessageUtils;
import cn.axdxa.common.core.utils.ServletUtils;
import cn.axdxa.common.core.utils.SpringUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.log.event.LogininforEvent;
import cn.axdxa.common.redis.utils.RedisUtils;
import cn.axdxa.common.web.config.properties.CaptchaProperties;
import cn.axdxa.system.domain.SysUser;
import cn.axdxa.system.domain.bo.SysUserBo;
import cn.axdxa.system.mapper.SysUserMapper;
import cn.axdxa.system.service.ISysUserService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 注册校验方法
 *
 * @author Lion Li
 */
@RequiredArgsConstructor
@Service
public class SysRegisterService {

    private final ISysUserService userService;
    private final SysUserMapper userMapper;
    private final CaptchaProperties captchaProperties;

    /**
     * 注册
     */
    public void register(RegisterBody registerBody) {
        String phonenumber = registerBody.getPhonenumber();
        String password = registerBody.getPassword();
        // 校验用户类型是否存在
        String userType = UserType.getUserType(registerBody.getUserType()).getUserType();

        boolean captchaEnabled = captchaProperties.getEnable();
        // 验证码开关
        if (captchaEnabled) {
            validateCaptcha(phonenumber, registerBody.getCode(), registerBody.getUuid());
        }
        SysUserBo sysUser = new SysUserBo();
        // 用户账号、姓名、手机号复用注册手机号（phone 字段需一并写入，否则 registerUser 复用手机号时会置空账号）
        sysUser.setUserName(phonenumber);
        sysUser.setNickName(phonenumber);
        sysUser.setPhonenumber(phonenumber);
        sysUser.setPassword(BCrypt.hashpw(password));
        sysUser.setUserType(userType);

        boolean exist = userMapper.exists(new LambdaQueryWrapper<SysUser>().eq(SysUser::getPhonenumber, phonenumber));
        if (exist) {
            throw new UserException("user.register.save.error", phonenumber);
        }
        boolean regFlag = userService.registerUser(sysUser);
        if (!regFlag) {
            throw new UserException("user.register.error");
        }
        recordLogininfor(phonenumber, Constants.REGISTER, MessageUtils.message("user.register.success"));
    }

    /**
     * 校验验证码
     *
     * @param username 用户名
     * @param code     验证码
     * @param uuid     唯一标识
     */
    public void validateCaptcha(String username, String code, String uuid) {
        String verifyKey = GlobalConstants.CAPTCHA_CODE_KEY + StringUtils.blankToDefault(uuid, "");
        String captcha = RedisUtils.getCacheObject(verifyKey);
        RedisUtils.deleteObject(verifyKey);
        if (captcha == null) {
            recordLogininfor(username, Constants.LOGIN_FAIL, MessageUtils.message("user.jcaptcha.expire"));
            throw new CaptchaExpireException();
        }
        if (!StringUtils.equalsIgnoreCase(code, captcha)) {
            recordLogininfor(username, Constants.LOGIN_FAIL, MessageUtils.message("user.jcaptcha.error"));
            throw new CaptchaException();
        }
    }

    /**
     * 记录登录信息
     *
     * @param username 用户名
     * @param status   状态
     * @param message  消息内容
     * @return
     */
    private void recordLogininfor(String username, String status, String message) {
        LogininforEvent logininforEvent = new LogininforEvent();
        logininforEvent.setUsername(username);
        logininforEvent.setStatus(status);
        logininforEvent.setMessage(message);
        logininforEvent.setRequest(ServletUtils.getRequest());
        SpringUtils.context().publishEvent(logininforEvent);
    }

}
