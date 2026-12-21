package cn.axdxa.biz.flow.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import cn.axdxa.biz.flow.domain.BizFlowHistory;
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
 * 流程历史视图对象 biz_flow_history
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@ExcelIgnoreUnannotated
@AutoMapper(target = BizFlowHistory.class)
public class BizFlowHistoryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 历史ID
     */
    @ExcelProperty(value = "历史ID")
    private Long historyId;

    /**
     * 流程实例ID
     */
    @ExcelProperty(value = "流程实例ID")
    private Long instanceId;

    /**
     * 流程标题（冗余，历史列表展示用）
     */
    private String title;

    /**
     * 业务类型（冗余，历史列表展示用）
     */
    private String businessType;

    /**
     * 业务主键ID（冗余，历史列表展示用）
     */
    private String businessId;

    /**
     * 任务ID
     */
    @ExcelProperty(value = "任务ID")
    private Long taskId;

    /**
     * 节点ID
     */
    @ExcelProperty(value = "节点ID")
    private Long nodeId;

    /**
     * 节点名称（快照）
     */
    @ExcelProperty(value = "节点名称", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "快=照")
    private String nodeName;

    /**
     * 操作人ID
     */
    @ExcelProperty(value = "操作人ID")
    private Long operatorId;
    /**
     * 操作人昵称（由 operatorId 翻译得到，不入库、不参与 Excel 导出）
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "operatorId")
    private String operatorNickName;

    /**
     * 操作类型（submit发起 approve通过 reject驳回 transfer转办 cancel撤销）
     */
    @ExcelProperty(value = "操作类型", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "s=ubmit发起,a=pprove通过,r=eject驳回,t=ransfer转办,c=ancel撤销")
    private String action;

    /**
     * 来源节点ID
     */
    @ExcelProperty(value = "来源节点ID")
    private Long fromNodeId;

    /**
     * 目标节点ID
     */
    @ExcelProperty(value = "目标节点ID")
    private Long toNodeId;

    /**
     * 操作意见
     */
    @ExcelProperty(value = "操作意见")
    private String commentContent;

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
