package cn.axdxa.system.domain.bo;

import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import cn.axdxa.system.domain.SysConfigTree;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 多级配置业务对象 sys_config_tree
 *
 * @author axdxa
 * @date 2026-09-20
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = SysConfigTree.class, reverseConvertGenerate = false)
public class SysConfigTreeBo extends BaseEntity {

    /**
     * 主键ID
     */
    @NotNull(message = "主键ID不能为空", groups = { EditGroup.class })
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
    @NotBlank(message = "配置名称不能为空", groups = { AddGroup.class, EditGroup.class })
    private String name;

    /**
     * 配置类型（配置域，同一 config_type 构成一棵树）
     */
    @NotBlank(message = "配置类型（配置域，同一 config_type 构成一棵树）不能为空", groups = { AddGroup.class, EditGroup.class })
    private String configType;

    /**
     * 配置键（可为空；全局唯一，业务按配置键引用本节点）
     */
    @Size(min = 0, max = 100, message = "配置键长度不能超过{max}个字符")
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
     * 备注
     */
    private String remark;


}
