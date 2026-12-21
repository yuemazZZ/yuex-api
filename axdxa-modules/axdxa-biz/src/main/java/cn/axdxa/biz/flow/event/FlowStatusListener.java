package cn.axdxa.biz.flow.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 流程状态变更监听器
 * <p>监听 {@link FlowStatusEvent}，根据「流程实例状态 + 业务类型 + 业务ID」执行后续业务操作</p>
 *
 * <p>事件由 {@code BizFlowServiceImpl} 在发起 / 通过 / 驳回 / 撤销时同步发布，
 * 与本方法处于同一事务，业务状态回写与流程状态变更保持原子性。</p>
 *
 * <p>新增业务类型时，在下方各 handler 中追加一个 {@code if} 分支分发到对应业务的回写方法即可
 * —— 各 handler 内先按 {@code event.getBusinessType()} 判定归属，再调该业务自己的
 * {@code updateStatusFromFlow(businessId, status)}，不要把回写逻辑写在本类里。</p>
 *
 * @author axdxa
 */
@Slf4j
@Component
public class FlowStatusListener {

    /**
     * 监听流程状态变更事件
     *
     * @param event 流程状态事件
     */
    @EventListener
    public void onFlowStatus(FlowStatusEvent event) {
        log.info("流程状态变更：instanceId={}, status={}, businessType={}, businessId={}",
            event.getInstanceId(), event.getStatus().getCode(), event.getBusinessType(), event.getBusinessId());
        switch (event.getStatus()) {
            case RUNNING -> handleStarted(event);
            case APPROVED -> handleApproved(event);
            case REJECTED -> handleRejected(event);
            case CANCELED -> handleCanceled(event);
        }
    }

    /**
     * 流程发起（或重新提交、驳回至中间节点后继续流转）后
     *
     * @param event 流程状态事件
     */
    private void handleStarted(FlowStatusEvent event) {
        // TODO 按 event.getBusinessType() 分发到对应业务的回写方法，如：
        //      if (FlowBusinessType.XXX.getCode().equals(event.getBusinessType())) {
        //          xxxService.updateStatusFromFlow(event.getBusinessId(), event.getStatus());
        //      }
    }

    /**
     * 流程通过后
     *
     * @param event 流程状态事件
     */
    private void handleApproved(FlowStatusEvent event) {
        // TODO 根据 event.getBusinessType() + event.getBusinessId() 做通过后的业务处理
    }

    /**
     * 流程驳回后
     *
     * @param event 流程状态事件
     */
    private void handleRejected(FlowStatusEvent event) {
        // TODO 根据 event.getBusinessType() + event.getBusinessId() 做驳回后的业务处理
    }

    /**
     * 流程撤销后
     *
     * @param event 流程状态事件
     */
    private void handleCanceled(FlowStatusEvent event) {
        // TODO 根据 event.getBusinessType() + event.getBusinessId() 做撤销后的业务处理
    }

}
