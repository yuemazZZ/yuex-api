package cn.axdxa.system.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 用户常用功能个性化对象 sys_user_quick_entry
 *
 * <p>语义：仅在该用户「有意见」时才写行。最终可见 = 有覆盖行 ? 覆盖行.visible : 目录.isDefault，
 * 这样管理员日后新增的默认条目对老用户自动可见，而用户主动隐藏的条目不会被管理员的改动复活。</p>
 *
 * @author axdxa
 * @date 2026-09-13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user_quick_entry")
public class SysUserQuickEntry extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id")
    private Long id;

    /**
     * 用户ID（关联 sys_user.user_id）
     */
    private Long userId;

    /**
     * 条目ID（关联 sys_quick_entry.entry_id）
     */
    private Long entryId;

    /**
     * 是否展示（0隐藏 1展示）
     */
    private String visible;

    /**
     * 用户自定义排序
     */
    private Integer orderNum;

}
