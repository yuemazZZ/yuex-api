package cn.axdxa.biz.flow.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import cn.axdxa.biz.flow.domain.BizFlowDefinition;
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
 * 流程定义视图对象 biz_flow_definition
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@ExcelIgnoreUnannotated
@AutoMapper(target = BizFlowDefinition.class)
public class BizFlowDefinitionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程定义ID
     */
    @ExcelProperty(value = "流程定义ID")
    private Long definitionId;

    /**
     * 流程名称
     */
    @ExcelProperty(value = "流程名称")
    private String flowName;

    /**
     * 流程标识（业务引用，如 leave/expense）
     */
    @ExcelProperty(value = "流程标识", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "业=务引用，如,l=eave/expense")
    private String flowKey;

    /**
     * 版本号
     */
    @ExcelProperty(value = "版本号")
    private Long version;

    /**
     * 状态（0启用 1停用）
     */
    @ExcelProperty(value = "状态", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "0=启用,1=停用")
    private String status;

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
