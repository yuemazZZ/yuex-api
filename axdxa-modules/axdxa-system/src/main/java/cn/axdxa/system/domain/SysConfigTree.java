package cn.axdxa.system.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 多级配置对象 sys_config_tree
 *
 * @author axdxa
 * @date 2026-09-20
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_config_tree")
public class SysConfigTree extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id")
    private Long id;

    /**
     * 父节点ID（顶层为 0）
     */
    private Long parentId;

    /**
     * 祖级列表（逗号分隔，如 0,100,101）
     */
    private String ancestors;

    /**
     * 配置名称
     */
    private String name;

    /**
     * 配置类型（配置域，同一 config_type 构成一棵树）
     */
    private String configType;

    /**
     * 配置键（可为空；全局唯一，业务按配置键引用本节点，空值不参与唯一约束）
     */
    private String configKey;

    /**
     * 配置值
     */
    private String configValue;

    /**
     * 同级显示顺序
     */
    private Long orderNum;

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;

    /**
     * 备注
     */
    private String remark;


}
