package cn.axdxa.system.mapper;

import cn.hutool.core.util.ObjectUtil;
import cn.axdxa.common.core.constant.SystemConstants;
import cn.axdxa.common.core.utils.StreamUtils;
import cn.axdxa.common.mybatis.annotation.DataColumn;
import cn.axdxa.common.mybatis.annotation.DataPermission;
import cn.axdxa.common.mybatis.core.mapper.BaseMapperPlus;
import cn.axdxa.system.domain.SysRole;
import cn.axdxa.system.domain.vo.SysRoleVo;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 角色表 数据层
 *
 * @author Lion Li
 */
public interface SysRoleMapper extends BaseMapperPlus<SysRole, SysRoleVo> {

    /**
     * 构建根据用户ID查询角色ID的SQL子查询
     *
     * @param userId 用户ID
     * @return 查询用户对应角色ID的SQL语句字符串
     */
    default String buildRoleByUserSql(Long userId) {
        return """
                select role_id from sys_user_role where user_id = %d
            """.formatted(userId);
    }

    /**
     * 根据角色 roleKey 查询角色ID
     *
     * <p>用于按约定角色标识取内置角色（如用户端注册默认授予「散户」角色）。</p>
     *
     * @param roleKey 角色标识
     * @return 角色ID；不存在返回 null
     */
    default Long selectRoleIdByKey(String roleKey) {
        SysRole role = this.selectOne(new LambdaQueryWrapper<SysRole>()
            .select(SysRole::getRoleId)
            .eq(SysRole::getRoleKey, roleKey));
        return ObjectUtil.isNull(role) ? null : role.getRoleId();
    }

    /**
     * 判断用户是否持有超级管理员角色
     *
     * <p>按 {@code sys_role.role_key = superadmin} 判定，不依赖用户ID/角色ID 的主键约定，
     * 供权限计算、数据权限绕过、超管账号保护等场景统一使用。</p>
     *
     * @param userId 用户ID
     * @return true 持有超级管理员角色
     */
    default boolean isSuperAdminRole(Long userId) {
        if (ObjectUtil.isNull(userId)) {
            return false;
        }
        return this.exists(new LambdaQueryWrapper<SysRole>()
            .eq(SysRole::getRoleKey, SystemConstants.SUPER_ADMIN_ROLE_KEY)
            .inSql(SysRole::getRoleId, this.buildRoleByUserSql(userId)));
    }

    /**
     * 查询超级管理员角色的角色ID列表
     *
     * <p>分配角色时用于剔除超管角色：非超级管理员账号不允许被授予该角色。</p>
     *
     * @return 超级管理员角色ID列表
     */
    default List<Long> selectSuperAdminRoleIds() {
        return StreamUtils.toList(
            this.selectList(new LambdaQueryWrapper<SysRole>()
                .select(SysRole::getRoleId)
                .eq(SysRole::getRoleKey, SystemConstants.SUPER_ADMIN_ROLE_KEY)),
            SysRole::getRoleId);
    }

    /**
     * 分页查询角色列表
     *
     * @param page         分页对象
     * @param queryWrapper 查询条件
     * @return 包含角色信息的分页结果
     */
    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default Page<SysRoleVo> selectPageRoleList(@Param("page") Page<SysRole> page, @Param(Constants.WRAPPER) Wrapper<SysRole> queryWrapper) {
        return this.selectVoPage(page, queryWrapper);
    }

    /**
     * 根据条件查询角色数据
     *
     * @param queryWrapper 查询条件
     * @return 角色数据集合信息
     */
    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<SysRoleVo> selectRoleList(@Param(Constants.WRAPPER) Wrapper<SysRole> queryWrapper) {
        return this.selectVoList(queryWrapper);
    }

    /**
     * 根据角色ID集合查询角色数量
     *
     * @param roleIds 角色ID列表
     * @return 匹配的角色数量
     */
    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default long selectRoleCount(List<Long> roleIds) {
        return this.selectCount(new LambdaQueryWrapper<SysRole>().in(SysRole::getRoleId, roleIds));
    }

    /**
     * 根据角色ID查询角色信息
     *
     * @param roleId 角色ID
     * @return 对应的角色信息
     */
    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default SysRoleVo selectRoleById(Long roleId) {
        return this.selectVoById(roleId);
    }

    /**
     * 根据用户ID查询角色
     *
     * @param userId 用户ID
     * @return 角色列表
     */
    default List<SysRoleVo> selectRolesByUserId(Long userId) {
        return this.selectVoList(new LambdaQueryWrapper<SysRole>()
            .select(SysRole::getRoleId, SysRole::getRoleName, SysRole::getRoleKey,
                SysRole::getRoleSort, SysRole::getDataScope, SysRole::getStatus)
            .inSql(SysRole::getRoleId, this.buildRoleByUserSql(userId)));
    }

}
