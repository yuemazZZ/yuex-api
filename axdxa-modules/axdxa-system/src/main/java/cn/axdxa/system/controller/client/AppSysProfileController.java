package cn.axdxa.system.controller.client;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.digest.BCrypt;
import cn.axdxa.common.core.domain.R;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.core.utils.file.MimeTypeUtils;
import cn.axdxa.common.idempotent.annotation.RepeatSubmit;
import cn.axdxa.common.log.annotation.Log;
import cn.axdxa.common.log.enums.BusinessType;
import cn.axdxa.common.mybatis.helper.DataPermissionHelper;
import cn.axdxa.common.satoken.utils.LoginHelper;
import cn.axdxa.system.domain.bo.SysUserBo;
import cn.axdxa.system.domain.bo.SysUserPasswordBo;
import cn.axdxa.system.domain.bo.SysUserProfileBo;
import cn.axdxa.system.domain.vo.ProfileUserVo;
import cn.axdxa.system.domain.vo.SysOssVo;
import cn.axdxa.system.domain.vo.SysUserVo;
import cn.axdxa.system.service.ISysOssService;
import cn.axdxa.system.service.ISysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;

/**
 * 用户端个人中心
 *
 * @author axdxa
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/client/system/user/profile")
public class AppSysProfileController {

    private final ISysUserService userService;
    private final ISysOssService ossService;

    /**
     * 获取当前用户个人信息（复用 ProfileUserVo 避免邮箱手机号被脱敏）
     */
    @SaCheckLogin
    @GetMapping
    public R<ProfileUserVo> profile() {
        SysUserVo user = userService.selectUserById(LoginHelper.getUserId());
        return R.ok(BeanUtil.toBean(user, ProfileUserVo.class));
    }

    /**
     * 修改个人信息
     *
     * @param profile 用户昵称、手机号、邮箱、性别等信息
     */
    @SaCheckLogin
    @RepeatSubmit
    @Log(title = "用户端个人信息", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<Void> updateProfile(@Validated @RequestBody SysUserProfileBo profile) {
        SysUserBo user = BeanUtil.toBean(profile, SysUserBo.class);
        user.setUserId(LoginHelper.getUserId());
        String username = LoginHelper.getUsername();
        if (StringUtils.isNotEmpty(user.getPhonenumber()) && !userService.checkPhoneUnique(user)) {
            return R.fail("修改用户'" + username + "'失败，手机号码已存在");
        }
        if (StringUtils.isNotEmpty(user.getEmail()) && !userService.checkEmailUnique(user)) {
            return R.fail("修改用户'" + username + "'失败，邮箱账号已存在");
        }
        int rows = DataPermissionHelper.ignore(() -> userService.updateUserProfile(user));
        if (rows > 0) {
            return R.ok();
        }
        return R.fail("修改个人信息异常，请联系管理员");
    }

    /**
     * 重置密码
     *
     * @param bo 旧密码与新密码
     */
    @SaCheckLogin
    @RepeatSubmit
    @Log(title = "用户端个人信息", businessType = BusinessType.UPDATE)
    @PutMapping("/updatePwd")
    public R<Void> updatePwd(@Validated @RequestBody SysUserPasswordBo bo) {
        SysUserVo user = userService.selectUserById(LoginHelper.getUserId());
        String password = user.getPassword();
        if (!BCrypt.checkpw(bo.getOldPassword(), password)) {
            return R.fail("修改密码失败，旧密码错误");
        }
        if (BCrypt.checkpw(bo.getNewPassword(), password)) {
            return R.fail("新密码不能与旧密码相同");
        }
        int rows = DataPermissionHelper.ignore(() -> userService.resetUserPwd(user.getUserId(), BCrypt.hashpw(bo.getNewPassword())));
        if (rows > 0) {
            // 改密成功即解除「强制修改初始密码」状态，无需重新登录
            LoginHelper.clearNeedChangePwd();
            return R.ok();
        }
        return R.fail("修改密码异常，请联系管理员");
    }

    /**
     * 头像上传
     *
     * @param avatarfile 用户头像文件
     */
    @SaCheckLogin
    @RepeatSubmit
    @Log(title = "用户端头像", businessType = BusinessType.UPDATE)
    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<AvatarVo> avatar(@RequestPart("avatarfile") MultipartFile avatarfile) {
        if (ObjectUtil.isNotNull(avatarfile) && !avatarfile.isEmpty()) {
            String extension = FileUtil.extName(avatarfile.getOriginalFilename());
            if (!StringUtils.equalsAnyIgnoreCase(extension, MimeTypeUtils.IMAGE_EXTENSION)) {
                return R.fail("文件格式不正确，请上传" + Arrays.toString(MimeTypeUtils.IMAGE_EXTENSION) + "格式");
            }
            SysOssVo oss = ossService.upload(avatarfile);
            String avatar = oss.getUrl();
            boolean updateSuccess = DataPermissionHelper.ignore(() -> userService.updateUserAvatar(LoginHelper.getUserId(), oss.getOssId()));
            if (updateSuccess) {
                return R.ok(new AvatarVo(avatar));
            }
        }
        return R.fail("上传图片异常，请联系管理员");
    }

    /**
     * 用户头像信息
     *
     * @param imgUrl 头像地址
     */
    public record AvatarVo(String imgUrl) {}
}
