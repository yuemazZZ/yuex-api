package cn.axdxa.biz.flow.domain;

import cn.axdxa.common.mybatis.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 流程定义对象 biz_flow_definition
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_flow_definition")
public class BizFlowDefinition extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程定义ID
     */
    @TableId(value = "definition_id")
    private Long definitionId;

    /**
     * 流程名称
     */
    private String flowName;

    /**
     * 流程标识（业务引用，如 leave/expense）
     */
    private String flowKey;

    /**
     * 状态（0启用 1停用）
     */
    private String status;

    /**
     * 版本号
     */
    private Long version;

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
