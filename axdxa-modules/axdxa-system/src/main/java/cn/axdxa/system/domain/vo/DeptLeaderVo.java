package cn.axdxa.system.domain.vo;

import cn.axdxa.common.translation.annotation.Translation;
import cn.axdxa.common.translation.constant.TransConstant;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 部门负责人视图对象（业务表单「选完单位 → 带出负责人」用）
 *
 * <p>只回两个字段：负责人 ID（表单要回填到自己的负责人字段）与昵称（标签上要显示）。
 * 昵称由服务端一并翻译回来，免得前端为显示一个名字再去调用户接口 —— 那条路要
 * {@code system:user:list} 权限，只被授予业务权限（如 {@code hazard:report:*}）的角色拿不到。</p>
 *
 * <p>部门没配 {@code sys_dept.leader} 时两个字段都是 null，前端把负责人清空即可
 * （表单那边自会以「负责人必填」拦下）。</p>
 *
 * @author axdxa
 * @date 2026-10-16
 */
@Data
public class DeptLeaderVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 负责人用户ID（关联 sys_user.user_id，取自 sys_dept.leader）
     */
    private Long userId;

    /**
     * 负责人昵称（由 {@code userId} 翻译而来，非落库字段）
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "userId")
    private String nickName;

}
