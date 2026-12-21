package cn.axdxa.biz.flow.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import cn.axdxa.biz.flow.domain.BizFlowTask;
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
 * 流程任务（实例节点，承载待办/已办/审批链路）视图对象 biz_flow_task
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@ExcelIgnoreUnannotated
@AutoMapper(target = BizFlowTask.class)
public class BizFlowTaskVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 任务ID
     */
    @ExcelProperty(value = "任务ID")
    private Long taskId;

    /**
     * 流程实例ID
     */
    @ExcelProperty(value = "流程实例ID")
    private Long instanceId;

    /**
     * 节点ID
     */
    @ExcelProperty(value = "节点ID")
    private Long nodeId;

    /**
     * 节点名称
     */
    private String nodeName;

    /**
     * 节点排序（冗余，按此展示链路）
     */
    @ExcelProperty(value = "节点排序", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "冗=余，按此展示链路")
    private Long nodeSort;

    /**
     * 当前处理人ID
     */
    @ExcelProperty(value = "当前处理人ID")
    private Long assigneeId;
    /**
     * 处理人昵称（由 assigneeId 翻译得到，不入库、不参与 Excel 导出）
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "assigneeId")
    private String assigneeNickName;

    /**
     * 候选处理人ID集合（逗号分隔，或签/待认领）
     */
    @ExcelProperty(value = "候选处理人ID集合", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "逗=号分隔，或签/待认领")
    private String candidateIds;

    /**
     * 原处理人ID（转办记录）
     */
    @ExcelProperty(value = "原处理人ID", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "转=办记录")
    private Long originalAssigneeId;

    /**
     * 原处理人昵称（由 originalAssigneeId 翻译得到，不入库、不参与 Excel 导出）
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "originalAssigneeId")
    private String originalAssigneeNickName;

    /**
     * 父任务ID（驳回回溯/会签子任务/转办链路）
     */
    @ExcelProperty(value = "父任务ID", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "驳=回回溯/会签子任务/转办链路")
    private Long parentTaskId;

    /**
     * 状态（0待办 1已通过 2已驳回 3已转办 4已撤销 5未到达 6已跳过）
     */
    @ExcelProperty(value = "状态", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "0=待办,1=已通过,2=已驳回,3=已转办,4=已撤销,5=未到达,6=已跳过")
    private String status;

    /**
     * 审批意见
     */
    @ExcelProperty(value = "审批意见")
    private String commentContent;

    /**
     * 指派时间
     */
    @ExcelProperty(value = "指派时间")
    private Date assignTime;

    /**
     * 处理时间
     */
    @ExcelProperty(value = "处理时间")
    private Date handleTime;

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
