package cn.yuex.system.service.impl;

import cn.yuex.common.core.constant.SystemConstants;
import cn.yuex.common.core.service.PermissionService;
import cn.yuex.system.service.ISysMenuService;
import cn.yuex.system.service.ISysPermissionService;
import cn.yuex.system.service.ISysRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

/**
 * 用户权限处理
 *
 * @author yuex
 */
@RequiredArgsConstructor
@Service
public class SysPermissionServiceImpl implements ISysPermissionService, PermissionService {

    private final ISysRoleService roleService;
    private final ISysMenuService menuService;

    /**
     * 获取角色数据权限
     *
     * <p>超级管理员按「是否持有 superadmin 角色」判定（不再依赖 user_id = 1）。</p>
     *
     * @param userId  用户id
     * @return 角色权限信息
     */
    @Override
    public Set<String> getRolePermission(Long userId) {
        Set<String> roles = new HashSet<>();
        // 超级管理员默认拥有超级管理员角色标识
        if (roleService.isSuperAdminRole(userId)) {
            roles.add(SystemConstants.SUPER_ADMIN_ROLE_KEY);
        } else {
            roles.addAll(roleService.selectRolePermissionByUserId(userId));
        }
        return roles;
    }

    /**
     * 获取菜单数据权限
     *
     * <p>超级管理员按「是否持有 superadmin 角色」判定（不再依赖 user_id = 1）。</p>
     *
     * @param userId  用户id
     * @return 菜单权限信息
     */
    @Override
    public Set<String> getMenuPermission(Long userId) {
        Set<String> perms = new HashSet<>();
        // 超级管理员拥有所有权限
        if (roleService.isSuperAdminRole(userId)) {
            perms.add("*:*:*");
        } else {
            perms.addAll(menuService.selectMenuPermsByUserId(userId));
        }
        return perms;
    }
}
