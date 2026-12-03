package cn.yuex.biz.flow.domain.bo;

import cn.yuex.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 审批流列表查询对象（我的待办/已办/发起通用筛选，可扩展更多筛选项）
 *
 * @author yuex
 * @date 2026-09-08
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class FlowQueryBo extends BaseEntity {

    /**
     * 业务类型
     */
    private String businessType;

}
