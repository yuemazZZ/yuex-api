package cn.axdxa.system.controller.client;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.hutool.core.util.ObjectUtil;
import cn.axdxa.common.core.domain.R;
import cn.axdxa.common.core.domain.model.LoginUser;
import cn.axdxa.common.mybatis.helper.DataPermissionHelper;
import cn.axdxa.common.satoken.utils.LoginHelper;
import cn.axdxa.system.domain.vo.SysUserVo;
import cn.axdxa.system.domain.vo.UserInfoVo;
import cn.axdxa.system.service.ISysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端用户信息
 *
 * @author axdxa
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/client/system/user")
public class AppSysUserController {

    private final ISysUserService userService;

    /**
     * 获取当前用户信息（与管理端 /system/user/getInfo 返回结构一致）
     */
    @SaCheckLogin
    @GetMapping("/getInfo")
    public R<UserInfoVo> getInfo() {
        UserInfoVo userInfoVo = new UserInfoVo();
        LoginUser loginUser = LoginHelper.getLoginUser();
        SysUserVo user = DataPermissionHelper.ignore(() -> userService.selectUserById(loginUser.getUserId()));
        if (ObjectUtil.isNull(user)) {
            return R.fail("用户信息不存在");
        }
        userInfoVo.setUser(user);
        userInfoVo.setRoles(loginUser.getRolePermission());
        userInfoVo.setPermissions(loginUser.getMenuPermission());
        // 前端刷新页面后据此恢复「强制修改初始密码」状态
        userInfoVo.setNeedChangePwd(LoginHelper.isNeedChangePwd());
        return R.ok(userInfoVo);
    }

}
