package cn.axdxa.system.domain.vo;

import cn.axdxa.common.translation.annotation.Translation;
import cn.axdxa.common.translation.constant.TransConstant;
import cn.axdxa.system.domain.SysQuickEntry;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 常用功能条目视图对象 sys_quick_entry
 *
 * @author axdxa
 * @date 2026-09-13
 */
@Data
@AutoMapper(target = SysQuickEntry.class)
public class SysQuickEntryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 条目ID
     */
    private Long entryId;

    /**
     * 条目名称
     */
    private String entryName;

    /**
     * 图标（OSS ID，关联 sys_oss.oss_id）
     *
     * <p>刻意不做原地翻译：管理端表单要用它给 ImageUpload 回显，而该组件只认 ossId。
     * 展示用的地址另见 {@link #iconUrl}。</p>
     */
    private Long icon;

    /**
     * 图标地址（由 icon 翻译为可直接访问的 URL，未设置图标时为 null）
     */
    @Translation(type = TransConstant.OSS_ID_TO_URL, mapper = "icon")
    private String iconUrl;

    /**
     * 跳转地址（站内路由路径或外链URL）
     */
    private String path;

    /**
     * 移动端路由（App 内跳转路径，选填）
     */
    private String appPath;

    /**
     * 跳转类型（0站内路由 1外链）
     */
    private String linkType;

    /**
     * 所需权限标识（为空则仅按路由可达性判断）
     */
    private String perms;

    /**
     * 是否默认展示（Y是 N否）
     */
    private String isDefault;

    /**
     * 显示顺序
     */
    private Integer orderNum;

    /**
     * 状态（0正常 1停用）
     */
    private String status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建者
     */
    private Long createBy;

    /**
     * 创建时间
     */
    private Date createTime;

}
