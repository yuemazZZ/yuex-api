package cn.axdxa.system.domain.vo;

import lombok.Data;

import java.util.Set;

/**
 * 登录用户信息
 *
 * @author Michelle.Chung
 */
@Data
public class UserInfoVo {

    /**
     * 用户基本信息
     */
    private SysUserVo user;

    /**
     * 菜单权限
     */
    private Set<String> permissions;

    /**
     * 角色权限
     */
    private Set<String> roles;

    /**
     * 是否需要强制修改初始密码（前端刷新页面后据此恢复强制改密状态）
     */
    private Boolean needChangePwd;

}
