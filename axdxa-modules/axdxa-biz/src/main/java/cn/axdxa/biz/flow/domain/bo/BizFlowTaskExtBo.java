package cn.axdxa.biz.flow.domain.bo;

import cn.axdxa.biz.flow.domain.BizFlowTaskExt;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 审批任务拓展（审批时上传的图片/附件等拓展数据）业务对象 biz_flow_task_ext
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = BizFlowTaskExt.class, reverseConvertGenerate = false)
public class BizFlowTaskExtBo extends BaseEntity {

    /**
     * 拓展ID
     */
    @NotNull(message = "拓展ID不能为空", groups = { EditGroup.class })
    private Long extId;

    /**
     * 审批任务ID
     */
    @NotNull(message = "审批任务ID不能为空", groups = { AddGroup.class, EditGroup.class })
    private Long taskId;

    /**
     * 拓展字段名（如 image/attachment/customField）
     */
    @NotBlank(message = "拓展字段名（如 image/attachment/customField）不能为空", groups = { AddGroup.class, EditGroup.class })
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


}
