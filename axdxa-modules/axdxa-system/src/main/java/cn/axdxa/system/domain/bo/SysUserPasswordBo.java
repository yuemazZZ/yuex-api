package cn.axdxa.system.domain.bo;

import cn.axdxa.common.core.constant.RegexConstants;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户密码修改bo
 */
@Data
public class SysUserPasswordBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 旧密码
     */
    @NotBlank(message = "旧密码不能为空")
    private String oldPassword;

    /**
     * 新密码
     * <p>强制使用强密码：8~20 位，且同时包含大写字母、小写字母、数字、特殊字符（@$!%*?&）</p>
     */
    @NotBlank(message = "新密码不能为空")
    @Size(min = 8, max = 20, message = "新密码长度必须在8到20个字符之间")
    @Pattern(regexp = RegexConstants.PASSWORD, message = "密码必须包含大写字母、小写字母、数字和特殊字符（@$!%*?&）")
    private String newPassword;
}
