package cn.axdxa.biz.flow.domain.vo;

import cn.axdxa.biz.flow.domain.BizFlowTaskExt;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 审批任务拓展（审批时上传的图片/附件等拓展数据）视图对象 biz_flow_task_ext
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@AutoMapper(target = BizFlowTaskExt.class)
public class BizFlowTaskExtVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 拓展ID
     */
    private Long extId;

    /**
     * 审批任务ID
     */
    private Long taskId;

    /**
     * 拓展字段名（如 image/attachment/customField）
     */
    private String fieldName;

    /**
     * 拓展字段值（图片/附件URL或JSON）
     */
    private String fieldValue;

    /**
     * 字段类型（text文本 image图片 file附件 json对象）
     */
    private String fieldType;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

}
