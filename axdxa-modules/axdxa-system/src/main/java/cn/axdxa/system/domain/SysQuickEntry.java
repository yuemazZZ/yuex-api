package cn.axdxa.system.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 常用功能条目对象 sys_quick_entry
 *
 * @author axdxa
 * @date 2026-09-13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_quick_entry")
public class SysQuickEntry extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 条目ID
     */
    @TableId(value = "entry_id")
    private Long entryId;

    /**
     * 条目名称
     */
    private String entryName;

    /**
     * 图标（OSS ID，关联 sys_oss.oss_id）
     */
    private Long icon;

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
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;

}
