package cn.axdxa.biz.flow.mapper;

import cn.axdxa.biz.flow.domain.BizFlowTask;
import cn.axdxa.biz.flow.domain.vo.BizFlowTaskVo;
import cn.axdxa.common.mybatis.core.mapper.BaseMapperPlus;
import org.apache.ibatis.annotations.Param;

/**
 * 流程任务（实例节点，承载待办/已办/审批链路）Mapper接口
 *
 * @author axdxa
 * @date 2026-09-07
 */
public interface BizFlowTaskMapper extends BaseMapperPlus<BizFlowTask, BizFlowTaskVo> {

    /**
     * 物理删除指定实例下排序大于指定值的下游任务（绕过逻辑删除，避免未到达占位任务堆积脏数据）
     *
     * @param instanceId 流程实例ID
     * @param afterSort  起始节点排序（删除该排序之后的下游任务）
     * @return 删除条数
     */
    int physicalDeleteDownstream(@Param("instanceId") Long instanceId, @Param("afterSort") Long afterSort);

}
