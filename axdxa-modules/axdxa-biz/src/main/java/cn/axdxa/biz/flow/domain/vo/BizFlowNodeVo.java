package cn.axdxa.biz.flow.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import cn.axdxa.biz.flow.domain.BizFlowNode;
import cn.axdxa.common.excel.annotation.ExcelDictFormat;
import cn.axdxa.common.excel.convert.ExcelDictConvert;
import cn.axdxa.common.translation.annotation.Translation;
import cn.axdxa.common.translation.constant.TransConstant;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;


/**
 * 流程节点视图对象 biz_flow_node
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@ExcelIgnoreUnannotated
@AutoMapper(target = BizFlowNode.class)
public class BizFlowNodeVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 节点ID
     */
    @ExcelProperty(value = "节点ID")
    private Long nodeId;

    /**
     * 流程定义ID
     */
    @ExcelProperty(value = "流程定义ID")
    private Long definitionId;

    /**
     * 节点名称
     */
    @ExcelProperty(value = "节点名称")
    private String nodeName;

    /**
     * 节点类型（0开始 1审批 2结束）
     */
    @ExcelProperty(value = "节点类型", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "0=开始,1=审批,2=结束")
    private String nodeType;

    /**
     * 节点排序（决定流转顺序）
     */
    @ExcelProperty(value = "节点排序", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "决=定流转顺序")
    private Long nodeSort;

    /**
     * 审批人类型（user指定成员 role指定角色 expr表达式）
     */
    @ExcelProperty(value = "审批人类型", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "u=ser指定成员,r=ole指定角色,e=xpr表达式")
    private String approverType;

    /**
     * 审批人配置（user/role存ID集合JSON，expr存#类名.方法名(参数)表达式）
     */
    @ExcelProperty(value = "审批人配置", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "u=ser/role存ID集合JSON，expr存#类名.方法名(参数)表达式")
    private String approverConfig;

    /**
     * 审批方式（single单人 all会签 any或签）
     */
    @ExcelProperty(value = "审批方式", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "s=ingle单人,a=ll会签,a=ny或签")
    private String approveMode;

    /**
     * 是否由上一审批人指定审批人（0否 1是；为1时审批人配置作为候选范围）
     */
    @ExcelProperty(value = "是否由上一审批人指定")
    private String pickAssignee;

    /**
     * 条件表达式（支持${}与SpringEL，发起及审批后按条件动态重建链路，不满足的节点删除，为空表示总是参与）
     */
    @ExcelProperty(value = "条件表达式", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "支=持${}与SpringEL，发起及审批后按条件动态重建链路，不满足的节点删除，为空表示总是参与")
    private String conditionExpr;

    /**
     * 备注
     */
    @ExcelProperty(value = "备注")
    private String remark;

    /**
     * 创建者
     */
    private Long createBy;
    /**
     * 创建人昵称（由 createBy 翻译得到，不入库、不参与 Excel 导出）
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "createBy")
    private String createByNickName;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新者
     */
    private Long updateBy;
    /**
     * 更新人昵称（由 updateBy 翻译得到，不入库、不参与 Excel 导出）
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "updateBy")
    private String updateByNickName;

    /**
     * 更新时间
     */
    private Date updateTime;


}
