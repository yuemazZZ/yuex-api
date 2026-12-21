package cn.axdxa.biz.flow.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import cn.axdxa.biz.flow.domain.BizFlowInstance;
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
 * 流程实例视图对象 biz_flow_instance
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@ExcelIgnoreUnannotated
@AutoMapper(target = BizFlowInstance.class)
public class BizFlowInstanceVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程实例ID
     */
    @ExcelProperty(value = "流程实例ID")
    private Long instanceId;

    /**
     * 流程定义ID
     */
    @ExcelProperty(value = "流程定义ID")
    private Long definitionId;

    /**
     * 业务类型
     */
    @ExcelProperty(value = "业务类型")
    private String businessType;

    /**
     * 业务主键ID
     */
    @ExcelProperty(value = "业务主键ID")
    private String businessId;

    /**
     * 流程标题
     */
    @ExcelProperty(value = "流程标题")
    private String title;

    /**
     * 发起人ID
     */
    @ExcelProperty(value = "发起人ID")
    private Long initiatorId;
    /**
     * 发起人昵称（由 initiatorId 翻译得到，不入库、不参与 Excel 导出）
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "initiatorId")
    private String initiatorNickName;

    /**
     * 状态（0进行中 1已通过 2已驳回 3已撤销）
     */
    @ExcelProperty(value = "状态", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "0=进行中,1=已通过,2=已驳回,3=已撤销")
    private String status;

    /**
     * 当前节点ID集合（逗号分隔，支持并行）
     */
    @ExcelProperty(value = "当前节点ID集合", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "逗=号分隔，支持并行")
    private String currentNodeIds;

    /**
     * 流程定义名称（冗余，我的发起列表展示用）
     */
    private String flowName;

    /**
     * 当前节点名称（逗号分隔，我的发起列表展示用）
     */
    private String currentNodeNames;

    /**
     * 发起时间
     */
    @ExcelProperty(value = "发起时间")
    private Date startTime;

    /**
     * 结束时间
     */
    @ExcelProperty(value = "结束时间")
    private Date endTime;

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
