package cn.axdxa.system.domain.bo;

import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.core.validate.dicts.DictPattern;
import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import cn.axdxa.system.domain.SysQuickEntry;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 常用功能条目业务对象 sys_quick_entry
 *
 * @author axdxa
 * @date 2026-09-13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = SysQuickEntry.class, reverseConvertGenerate = false)
public class SysQuickEntryBo extends BaseEntity {

    /**
     * 条目ID
     */
    @NotNull(message = "条目ID不能为空", groups = { EditGroup.class })
    private Long entryId;

    /**
     * 条目名称
     */
    @NotBlank(message = "条目名称不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 50, message = "条目名称长度不能超过 50 个字符", groups = { AddGroup.class, EditGroup.class })
    private String entryName;

    /**
     * 图标（OSS ID，关联 sys_oss.oss_id）
     */
    private Long icon;

    /**
     * 跳转地址（站内路由路径或外链URL）
     */
    @NotBlank(message = "跳转地址不能为空", groups = { AddGroup.class, EditGroup.class })
    @Size(max = 255, message = "跳转地址长度不能超过 255 个字符", groups = { AddGroup.class, EditGroup.class })
    private String path;

    /**
     * 移动端路由（App 内跳转路径，选填）
     */
    @Size(max = 255, message = "移动端路由长度不能超过 255 个字符", groups = { AddGroup.class, EditGroup.class })
    private String appPath;

    /**
     * 跳转类型（0站内路由 1外链）
     */
    @NotBlank(message = "跳转类型不能为空", groups = { AddGroup.class, EditGroup.class })
    // separator 必须显式传空串：@DictPattern 的 separator() 没有默认值，而校验器在读到空串时才回退到 ","
    @DictPattern(dictType = "sys_quick_entry_link_type", separator = "", message = "跳转类型取值无效", groups = { AddGroup.class, EditGroup.class })
    private String linkType;

    /**
     * 所需权限标识（为空则仅按路由可达性判断）
     */
    @Size(max = 100, message = "权限标识长度不能超过 100 个字符", groups = { AddGroup.class, EditGroup.class })
    private String perms;

    /**
     * 是否默认展示（Y是 N否）
     */
    @DictPattern(dictType = "sys_yes_no", separator = "", message = "是否默认展示取值无效", groups = { AddGroup.class, EditGroup.class })
    private String isDefault;

    /**
     * 显示顺序
     */
    private Integer orderNum;

    /**
     * 状态（0正常 1停用）
     */
    @DictPattern(dictType = "sys_normal_disable", separator = "", message = "状态取值无效", groups = { AddGroup.class, EditGroup.class })
    private String status;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注长度不能超过 500 个字符", groups = { AddGroup.class, EditGroup.class })
    private String remark;

}
