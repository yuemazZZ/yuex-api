package cn.axdxa.biz.flow.event;

import cn.axdxa.biz.flow.domain.BizFlowInstance;
import cn.axdxa.biz.flow.enums.FlowInstanceStatus;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.io.Serial;

/**
 * 流程状态变更事件（发起 / 通过 / 驳回 / 撤销）
 * <p>业务侧可通过 {@link org.springframework.context.event.EventListener} 监听该事件，
 * 根据「流程实例状态 + 业务类型 + 业务ID」执行后续业务操作</p>
 *
 * @author axdxa
 */
@Getter
public class FlowStatusEvent extends ApplicationEvent {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程实例
     */
    private final BizFlowInstance instance;

    /**
     * 流程实例状态（发起后 RUNNING / 已通过 APPROVED / 已驳回 REJECTED / 已撤销 CANCELED）
     */
    private final FlowInstanceStatus status;

    /**
     * 触发本次状态变更的操作人ID（发起人 / 审批人 / 撤销人）
     *
     * <p>由引擎在 publish 时显式传入，而不是让监听器去读 {@code LoginHelper}：
     * 通知发送已异步化（见 {@code FlowNotifyListener}），异步线程里没有 Sa-Token 请求上下文，
     * 读取只会静默拿到 null 且不留任何日志。</p>
     */
    private final Long operatorId;

    public FlowStatusEvent(BizFlowInstance instance, FlowInstanceStatus status, Long operatorId) {
        super(instance);
        this.instance = instance;
        this.status = status;
        this.operatorId = operatorId;
    }

    /**
     * 流程实例ID
     */
    public Long getInstanceId() {
        return instance.getInstanceId();
    }

    /**
     * 流程定义ID
     */
    public Long getDefinitionId() {
        return instance.getDefinitionId();
    }

    /**
     * 业务类型
     */
    public String getBusinessType() {
        return instance.getBusinessType();
    }

    /**
     * 业务ID
     */
    public String getBusinessId() {
        return instance.getBusinessId();
    }

}
