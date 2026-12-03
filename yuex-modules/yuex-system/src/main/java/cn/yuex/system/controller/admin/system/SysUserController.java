package cn.yuex.system.controller.admin.system;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.lang.tree.Tree;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.digest.BCrypt;
import cn.yuex.common.core.constant.SystemConstants;
import cn.yuex.common.core.domain.R;
import cn.yuex.common.core.domain.model.LoginUser;
import cn.yuex.common.core.exception.ServiceException;
import cn.yuex.common.core.utils.StreamUtils;
import cn.yuex.common.core.utils.StringUtils;
import cn.yuex.common.encrypt.annotation.ApiEncrypt;
import cn.yuex.common.excel.core.ExcelResult;
import cn.yuex.common.excel.utils.ExcelUtil;
import cn.yuex.common.idempotent.annotation.RepeatSubmit;
import cn.yuex.common.log.annotation.Log;
import cn.yuex.common.log.enums.BusinessType;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import cn.yuex.common.mybatis.helper.DataPermissionHelper;
import cn.yuex.common.satoken.utils.LoginHelper;
import cn.yuex.common.web.core.BaseController;
import cn.yuex.system.domain.bo.SysDeptBo;
import cn.yuex.system.domain.bo.SysPostBo;
import cn.yuex.system.domain.bo.SysRoleBo;
import cn.yuex.system.domain.bo.SysUserBo;
import cn.yuex.system.domain.vo.SysRoleVo;
import cn.yuex.system.domain.vo.SysUserExportVo;
import cn.yuex.system.domain.vo.SysUserImportVo;
import cn.yuex.system.domain.vo.SysUserInfoVo;
import cn.yuex.system.domain.vo.SysUserVo;
import cn.yuex.system.domain.vo.UserInfoVo;
import cn.yuex.system.listener.SysUserImportListener;
import cn.yuex.system.service.ISysDeptService;
import cn.yuex.system.service.ISysPostService;
import cn.yuex.system.service.ISysRoleService;
import cn.yuex.system.service.ISysUserService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 用户信息
 *
 * @author Lion Li
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/user")
public class SysUserController extends BaseController {

    /**
     * 管理端录入密码规则：5~20 位，且不能包含 {@code < > " ' \ |}（与前端保持一致，系统初始密码 123456 合法）
     */
    private static final Pattern ADMIN_PASSWORD_PATTERN = Pattern.compile("^[^<>\"'|\\\\]{5,20}$");

    private final ISysUserService userService;
    private final ISysRoleService roleService;
    private final ISysPostService postService;
    private final ISysDeptService deptService;

    /**
     * 获取用户列表
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/list")
    public TableDataInfo<SysUserVo> list(SysUserBo user, PageQuery pageQuery) {
        return userService.selectPageUserList(user, pageQuery);
    }

    /**
     * 导出用户列表
     */
    @Log(title = "用户管理", businessType = BusinessType.EXPORT)
    @SaCheckPermission("system:user:export")
    @PostMapping("/export")
    public void export(SysUserBo user, HttpServletResponse response) {
        List<SysUserExportVo> list = userService.selectUserExportList(user);
        ExcelUtil.exportExcel(list, "用户数据", SysUserExportVo.class, response);
    }

    /**
     * 导入数据
     *
     * @param file          导入文件
     * @param updateSupport 是否更新已存在数据
     */
    @Log(title = "用户管理", businessType = BusinessType.IMPORT)
    @SaCheckPermission("system:user:import")
    @PostMapping(value = "/importData", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<Void> importData(@RequestPart("file") MultipartFile file, boolean updateSupport) throws Exception {
        ExcelResult<SysUserImportVo> result = ExcelUtil.importExcel(file.getInputStream(), SysUserImportVo.class, new SysUserImportListener(updateSupport));
        return R.ok(result.getAnalysis());
    }

    /**
     * 获取导入模板
     */
    @PostMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response) {
        ExcelUtil.exportExcel(new ArrayList<>(), "用户数据", SysUserImportVo.class, response);
    }

    /**
     * 获取用户信息
     *
     * @return 用户信息
     */
    @GetMapping("/getInfo")
    public R<UserInfoVo> getInfo() {
        UserInfoVo userInfoVo = new UserInfoVo();
        LoginUser loginUser = LoginHelper.getLoginUser();
        SysUserVo user = DataPermissionHelper.ignore(() -> userService.selectUserById(loginUser.getUserId()));
        if (ObjectUtil.isNull(user)) {
            return R.fail("没有权限访问用户数据!");
        }
        userInfoVo.setUser(user);
        userInfoVo.setPermissions(loginUser.getMenuPermission());
        userInfoVo.setRoles(loginUser.getRolePermission());
        // 前端刷新页面后据此恢复「强制修改初始密码」状态
        userInfoVo.setNeedChangePwd(LoginHelper.isNeedChangePwd());
        return R.ok(userInfoVo);
    }

    /**
     * 根据用户编号获取详细信息
     *
     * @param userId 用户ID
     */
    @SaCheckPermission("system:user:query")
    @GetMapping(value = {"/", "/{userId}"})
    public R<SysUserInfoVo> getInfo(@PathVariable(value = "userId", required = false) Long userId) {
        SysUserInfoVo userInfoVo = new SysUserInfoVo();
        if (ObjectUtil.isNotNull(userId)) {
            userService.checkUserDataScope(userId);
            SysUserVo sysUser = userService.selectUserById(userId);
            userInfoVo.setUser(sysUser);
            userInfoVo.setRoleIds(roleService.selectRoleListByUserId(userId));
            Long deptId = sysUser.getDeptId();
            if (ObjectUtil.isNotNull(deptId)) {
                SysPostBo postBo = new SysPostBo();
                postBo.setDeptId(deptId);
                userInfoVo.setPosts(postService.selectPostList(postBo));
                userInfoVo.setPostIds(postService.selectPostListByUserId(userId));
            }
        }
        SysRoleBo roleBo = new SysRoleBo();
        roleBo.setStatus(SystemConstants.NORMAL);
        List<SysRoleVo> roles = roleService.selectRoleList(roleBo);
        userInfoVo.setRoles(roleService.isSuperAdminRole(userId) ? roles : StreamUtils.filter(roles, r -> !r.isSuperAdmin()));
        return R.ok(userInfoVo);
    }

    /**
     * 新增用户
     */
    @SaCheckPermission("system:user:add")
    @Log(title = "用户管理", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Void> add(@Validated @RequestBody SysUserBo user) {
        // 用户账号复用手机号
        user.setUserName(user.getPhonenumber());
        deptService.checkDeptDataScope(user.getDeptId());
        if (StringUtils.isNotEmpty(user.getPhonenumber()) && !userService.checkPhoneUnique(user)) {
            return R.fail("新增用户'" + user.getPhonenumber() + "'失败，手机号码已存在");
        } else if (StringUtils.isNotEmpty(user.getEmail()) && !userService.checkEmailUnique(user)) {
            return R.fail("新增用户'" + user.getPhonenumber() + "'失败，邮箱账号已存在");
        }
        // 管理端录入的密码与前端同规则校验（允许系统初始密码 123456，P1 强密码只在本人改密时强制）
        validateAdminPassword(user.getPassword());
        user.setPassword(BCrypt.hashpw(user.getPassword()));
        return toAjax(userService.insertUser(user));
    }

    /**
     * 修改用户
     */
    @SaCheckPermission("system:user:edit")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping
    public R<Void> edit(@Validated @RequestBody SysUserBo user) {
        // 用户账号复用手机号：账号不在此处赋值，交由 updateUser 按「已有账号保持原值、为空才用手机号补齐」处理
        userService.checkUserAllowed(user.getUserId());
        userService.checkUserDataScope(user.getUserId());
        deptService.checkDeptDataScope(user.getDeptId());
        if (StringUtils.isNotEmpty(user.getPhonenumber()) && !userService.checkPhoneUnique(user)) {
            return R.fail("修改用户'" + user.getPhonenumber() + "'失败，手机号码已存在");
        } else if (StringUtils.isNotEmpty(user.getEmail()) && !userService.checkEmailUnique(user)) {
            return R.fail("修改用户'" + user.getPhonenumber() + "'失败，邮箱账号已存在");
        }
        // 「修改用户」不允许变更密码：密码统一走「重置密码」(system:user:resetPwd) 或本人改密（校验旧密码 + P1 强密码），
        // 否则仅有编辑权限的人可绕过重置密码权限直接改密
        user.setPassword(null);
        return toAjax(userService.updateUser(user));
    }

    /**
     * 删除用户
     *
     * @param userIds 角色ID串
     */
    @SaCheckPermission("system:user:remove")
    @Log(title = "用户管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{userIds}")
    public R<Void> remove(@PathVariable Long[] userIds) {
        if (ArrayUtil.contains(userIds, LoginHelper.getUserId())) {
            return R.fail("当前用户不能删除");
        }
        return toAjax(userService.deleteUserByIds(userIds));
    }

    /**
     * 根据用户ID串批量获取用户基础信息
     *
     * @param userIds 用户ID串
     * @param deptId  部门ID
     */
    @SaCheckPermission("system:user:query")
    @GetMapping("/optionselect")
    public R<List<SysUserVo>> optionselect(@RequestParam(required = false) Long[] userIds,
                                           @RequestParam(required = false) Long deptId) {
        return R.ok(userService.selectUserByIds(ArrayUtil.isEmpty(userIds) ? null : List.of(userIds), deptId));
    }

    /**
     * 重置密码
     */
    @ApiEncrypt
    @SaCheckPermission("system:user:resetPwd")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping("/resetPwd")
    public R<Void> resetPwd(@RequestBody SysUserBo user) {
        userService.checkUserAllowed(user.getUserId());
        userService.checkUserDataScope(user.getUserId());
        // 与新增用户同规则校验（允许重置为系统初始密码 123456，P1 强密码只在本人改密时强制）
        validateAdminPassword(user.getPassword());
        user.setPassword(BCrypt.hashpw(user.getPassword()));
        return toAjax(userService.resetUserPwd(user.getUserId(), user.getPassword()));
    }

    /**
     * 状态修改
     */
    @SaCheckPermission("system:user:edit")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping("/changeStatus")
    public R<Void> changeStatus(@RequestBody SysUserBo user) {
        userService.checkUserAllowed(user.getUserId());
        userService.checkUserDataScope(user.getUserId());
        return toAjax(userService.updateUserStatus(user.getUserId(), user.getStatus()));
    }

    /**
     * 根据用户编号获取授权角色
     *
     * @param userId 用户ID
     */
    @SaCheckPermission("system:user:query")
    @GetMapping("/authRole/{userId}")
    public R<SysUserInfoVo> authRole(@PathVariable Long userId) {
        userService.checkUserDataScope(userId);
        SysUserVo user = userService.selectUserById(userId);
        List<SysRoleVo> roles = roleService.selectRolesAuthByUserId(userId);
        SysUserInfoVo userInfoVo = new SysUserInfoVo();
        userInfoVo.setUser(user);
        userInfoVo.setRoles(roleService.isSuperAdminRole(userId) ? roles : StreamUtils.filter(roles, r -> !r.isSuperAdmin()));
        return R.ok(userInfoVo);
    }

    /**
     * 用户授权角色
     *
     * @param userId  用户Id
     * @param roleIds 角色ID串
     */
    @SaCheckPermission("system:user:edit")
    @Log(title = "用户管理", businessType = BusinessType.GRANT)
    @RepeatSubmit()
    @PutMapping("/authRole")
    public R<Void> insertAuthRole(Long userId, Long[] roleIds) {
        userService.checkUserDataScope(userId);
        userService.insertUserAuth(userId, roleIds);
        return R.ok();
    }

    /**
     * 获取部门树列表
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/deptTree")
    public R<List<Tree<Long>>> deptTree(SysDeptBo dept) {
        return R.ok(deptService.selectDeptTreeList(dept));
    }

    /**
     * 获取部门下的用户信息（负责人候选人下拉）
     *
     * <p>默认只取前 50 条，输入关键字再按昵称 / 手机号模糊查（纯数字按手机号，其余按昵称）；
     * {@code userId} 用于回显已选负责人 —— 默认批次里可能没有他，不带回的话下拉只显示一个裸 ID。</p>
     *
     * @param deptId  部门ID
     * @param keyword 昵称 / 手机号模糊关键字，为空不过滤
     * @param userId  已选用户ID，非空时一并带回
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/list/dept/{deptId}")
    public R<List<SysUserVo>> listByDept(@PathVariable @NotNull Long deptId,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) Long userId) {
        return R.ok(userService.selectUserListByDept(deptId, keyword, userId));
    }

    /**
     * 忽略数据权限的列表
     */
    @SaCheckLogin
    @GetMapping("/listIgnoreDataScope")
    public TableDataInfo<SysUserVo> listIgnoreDataScope(SysUserBo user, PageQuery pageQuery) {
        return DataPermissionHelper.ignore(() -> userService.selectPageUserList(user, pageQuery));
    }

    /**
     * 忽略数据权限的部门树列表
     */
    @SaCheckLogin
    @GetMapping("/deptTreeIgnoreDataScope")
    public R<List<Tree<Long>>> deptTreeIgnoreDataScope(SysDeptBo dept) {
        return R.ok(DataPermissionHelper.ignore(() -> deptService.selectDeptTreeList(dept)));
    }

    /**
     * 根据用户ID串批量获取用户基础信息（忽略数据权限，仅需登录）
     *
     * <p>给「选人组件」回显已选的人用：组件里能选到谁由 {@code /listIgnoreDataScope} 决定（仅需登录），
     * 回显却要 {@code system:user:query}，两个接口的权限口径对不上 —— 比如检查计划里只有
     * {@code check:plan:*} 的人，打开弹窗能搜到人，一预选就 403。</p>
     */
    @SaCheckLogin
    @GetMapping("/optionselectIgnoreDataScope")
    public R<List<SysUserVo>> optionselectIgnoreDataScope(@RequestParam(required = false) Long[] userIds,
                                                          @RequestParam(required = false) Long deptId) {
        return R.ok(DataPermissionHelper.ignore(
            () -> userService.selectUserByIds(ArrayUtil.isEmpty(userIds) ? null : List.of(userIds), deptId)));
    }

    /**
     * 校验管理端录入的密码（新增用户 / 重置密码）
     *
     * <p>沿用前端规则，允许系统初始密码（如 123456）；「修改本人密码」的 P1 强密码校验
     * 由 {@code SysUserPasswordBo} 统一约束，不在此处强制，否则初始密码流程无法使用。</p>
     *
     * @param password 明文密码
     */
    private void validateAdminPassword(String password) {
        if (StringUtils.isBlank(password)) {
            throw new ServiceException("用户密码不能为空");
        }
        if (!ADMIN_PASSWORD_PATTERN.matcher(password).matches()) {
            throw new ServiceException("用户密码长度必须介于 5 和 20 之间，且不能包含非法字符：< > \" ' \\ |");
        }
    }

}
