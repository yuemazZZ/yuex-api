package cn.axdxa.system.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import cn.axdxa.common.excel.annotation.ExcelDictFormat;
import cn.axdxa.common.excel.convert.ExcelDictConvert;
import cn.axdxa.system.domain.SysMessage;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;


/**
 * 消息通知视图对象 sys_message
 *
 * @author axdxa
 * @date 2026-09-08
 */
@Data
@ExcelIgnoreUnannotated
@AutoMapper(target = SysMessage.class)
public class SysMessageVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 消息ID
     */
    @ExcelProperty(value = "消息ID")
    private Long messageId;

    /**
     * 接收人ID
     */
    @ExcelProperty(value = "接收人ID")
    private Long receiveUserId;

    /**
     * 接收人昵称
     */
    private String receiveNickName;

    /**
     * 消息标题
     */
    @ExcelProperty(value = "消息标题")
    private String title;

    /**
     * 消息内容
     */
    @ExcelProperty(value = "消息内容")
    private String content;

    /**
     * 消息类型（1业务 2流程）
     */
    @ExcelProperty(value = "消息类型", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "1=业务,2=流程")
    private String messageType;

    /**
     * 业务类型（1承包商管理 2隐患排查）
     */
    @ExcelProperty(value = "业务类型", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "1=承包商管理,2=隐患排查")
    private String businessType;

    /**
     * 业务ID（关联具体业务记录主键，与 biz_flow_instance.business_id 对齐）
     */
    @ExcelProperty(value = "业务ID", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "关=联具体业务记录主键，与,b=iz_flow_instance.business_id,对=齐")
    private String businessId;

    /**
     * 流程任务ID（关联 biz_flow_task.task_id，仅流程类消息）
     */
    @ExcelProperty(value = "流程任务ID", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "关=联,b=iz_flow_task.task_id，仅流程类消息")
    private Long flowTaskId;

    /**
     * PC端跳转地址
     */
    @ExcelProperty(value = "PC端跳转地址")
    private String pcUrl;

    /**
     * APP端跳转地址
     */
    @ExcelProperty(value = "APP端跳转地址")
    private String appUrl;

    /**
     * 是否已读（0未读 1已读）
     */
    @ExcelProperty(value = "是否已读", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "0=未读,1=已读")
    private String readFlag;

    /**
     * 阅读时间
     */
    @ExcelProperty(value = "阅读时间")
    private Date readTime;

    /**
     * 接收时间（即创建时间，未读消息没有阅读时间，列表按此列展示）
     */
    @ExcelProperty(value = "接收时间")
    private Date createTime;


}
