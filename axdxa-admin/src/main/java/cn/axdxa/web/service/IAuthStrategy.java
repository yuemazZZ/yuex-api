package cn.axdxa.web.service;


import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.SpringUtils;
import cn.axdxa.common.satoken.utils.LoginHelper;
import cn.axdxa.system.domain.vo.SysClientVo;
import cn.axdxa.web.domain.vo.LoginVo;

/**
 * 授权策略
 *
 * @author Michelle.Chung
 */
public interface IAuthStrategy {

    String BASE_NAME = "AuthStrategy";

    /**
     * 登录
     *
     * @param body      登录对象
     * @param client    授权管理视图对象
     * @param grantType 授权类型
     * @return 登录验证信息
     */
    static LoginVo login(String body, SysClientVo client, String grantType) {
        // 授权类型和客户端id
        String beanName = grantType + BASE_NAME;
        if (!SpringUtils.containsBean(beanName)) {
            throw new ServiceException("授权类型不正确!");
        }
        IAuthStrategy instance = SpringUtils.getBean(beanName);
        LoginVo loginVo = instance.login(body, client);
        // 登录完成后统一回填「是否需要强制修改初始密码」，管理端/用户端登录响应保持一致
        loginVo.setNeedChangePwd(LoginHelper.isNeedChangePwd());
        return loginVo;
    }

    /**
     * 登录
     *
     * @param body   登录对象
     * @param client 授权管理视图对象
     * @return 登录验证信息
     */
    LoginVo login(String body, SysClientVo client);

}
