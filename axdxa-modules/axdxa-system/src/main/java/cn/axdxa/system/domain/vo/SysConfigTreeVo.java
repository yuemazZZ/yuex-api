package cn.axdxa.system.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import cn.axdxa.common.excel.annotation.ExcelDictFormat;
import cn.axdxa.common.excel.convert.ExcelDictConvert;
import cn.axdxa.system.domain.SysConfigTree;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;


/**
 * 多级配置视图对象 sys_config_tree
 *
 * @author axdxa
 * @date 2026-09-20
 */
@Data
@ExcelIgnoreUnannotated
@AutoMapper(target = SysConfigTree.class)
public class SysConfigTreeVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 父节点ID（顶层为 0）
     */
    private Long parentId;

    /**
     * 配置名称
     */
    @ExcelProperty(value = "配置名称")
    private String name;

    /**
     * 配置类型（配置域，同一 config_type 构成一棵树）
     */
    @ExcelProperty(value = "配置类型", converter = ExcelDictConvert.class)
    @ExcelDictFormat(dictType = "sys_config_tree_type")
    private String configType;

    /**
     * 配置键（可为空；全局唯一，业务按配置键引用本节点）
     */
    @ExcelProperty(value = "配置键")
    private String configKey;

    /**
     * 配置值
     */
    @ExcelProperty(value = "配置值")
    private String configValue;

    /**
     * 同级显示顺序
     */
    @ExcelProperty(value = "同级显示顺序")
    private Long orderNum;

    /**
     * 创建时间
     */
    @ExcelProperty(value = "创建时间")
    private Date createTime;

    /**
     * 备注
     */
    @ExcelProperty(value = "备注")
    private String remark;

    /**
     * 子节点（前端树形表格用，由 handleTree 按 parentId 组装，后端不填充）
     */
    private List<SysConfigTreeVo> children = new ArrayList<>();

}
