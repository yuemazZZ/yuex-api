package cn.axdxa.biz.flow.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 审批任务拓展（审批时上传的图片/附件等拓展数据）对象 biz_flow_task_ext
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_flow_task_ext")
public class BizFlowTaskExt extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 拓展ID
     */
    @TableId(value = "ext_id")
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
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;


}
