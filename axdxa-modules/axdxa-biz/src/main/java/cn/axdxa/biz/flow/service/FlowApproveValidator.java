package cn.axdxa.biz.flow.service;

import cn.axdxa.biz.flow.domain.BizFlowInstance;
import cn.axdxa.biz.flow.domain.BizFlowNode;
import cn.axdxa.biz.flow.domain.BizFlowTask;
import cn.axdxa.biz.flow.domain.bo.BizFlowApproveBo;

/**
 * 流程「同意」前的业务放行校验器
 *
 * <p>由业务模块实现，在 {@code BizFlowServiceImpl#approve} 把任务置为已通过**之前**同步调用：
 * 不通过直接抛 {@code ServiceException}，整个同意动作回滚。典型用途是「本节点还有条目没逐条处理」——
 * 这类业务把逐条判定落在 {@code biz_flow_item_decision}，由本校验器在点「同意」（即流程的确定）时统一拦截，
 * 避免绕过业务页面直接调流程同意接口。</p>
 *
 * <p>流程引擎不感知具体业务：校验器按 {@code businessType} 自行过滤，未命中直接返回。</p>
 *
 * @author axdxa
 * @date 2026-10-21
 */
public interface FlowApproveValidator {

    /**
     * 是否处理该业务类型
     *
     * @param businessType 流程实例的业务类型
     * @return 是否由本校验器处理
     */
    boolean supports(String businessType);

    /**
     * 校验当前节点是否允许「同意」
     *
     * @param instance 流程实例
     * @param task     当前任务
     * @param node     当前节点（可为 null，节点被删时不做逐条校验）
     * @param bo       本次同意入参（含审批拓展数据，签名等业务数据从这里取）
     */
    void validate(BizFlowInstance instance, BizFlowTask task, BizFlowNode node, BizFlowApproveBo bo);

    /**
     * 转办成功后的业务回调（默认空实现）
     *
     * <p>在 {@code BizFlowServiceImpl#transfer} 生成新待办任务之后、同一事务内同步调用：
     * 业务上「谁在这个节点」被记在业务表里的（如业务表把各节点签署人各存一列），
     * 转办后要把对应的人换成接手人，否则接手人同意时对不上自己的角色。</p>
     *
     * @param instance      流程实例
     * @param task          被转办的原任务（{@code assigneeId} 仍是原处理人）
     * @param newAssigneeId 接手人ID
     */
    default void afterTransfer(BizFlowInstance instance, BizFlowTask task, Long newAssigneeId) {
        // 默认无业务副作用
    }

}
