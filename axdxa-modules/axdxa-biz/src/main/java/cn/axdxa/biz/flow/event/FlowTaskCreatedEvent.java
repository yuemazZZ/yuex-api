package cn.axdxa.biz.flow.event;

import cn.axdxa.biz.flow.domain.BizFlowInstance;
import cn.axdxa.biz.flow.domain.BizFlowNode;
import cn.axdxa.biz.flow.domain.BizFlowTask;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.io.Serial;
import java.util.List;

/**
 * 流程待办任务创建事件（节点激活 / 转办）
 *
 * <p>由 {@code BizFlowServiceImpl} 在 {@code createTasks()} 与 {@code transfer()} 中发布，
 * 携带本次新插入的 {@link BizFlowTask}（主键 taskId 已回填）。监听方据此向拿到待办的人推送提醒。</p>
 *
 * <p>仅在任务状态为 {@code PENDING}（此刻真的有人要办）时发布；
 * 链路预生成的 {@code NOT_REACHED} 任务不发布，避免通知尚未轮到的节点审批人。</p>
 *
 * <p>⚠️ 只读约定：事件持有的是 {@code instance} / {@code node} 的<b>引用</b>而非快照，
 * 而引擎在 publish 之后还会继续改这些对象（如 {@code start()} 的 {@code updateCurrentNodeIds}
 * + {@code updateById}），且监听侧已异步化、读取发生在另一个线程。
 * 因此监听方<b>只允许读那些创建后不再变更的字段</b>
 * （instance 的 businessType / businessId / title / initiatorId、node 的 nodeName），
 * 需要其他字段请在事件里补快照值。</p>
 *
 * @author axdxa
 */
@Getter
public class FlowTaskCreatedEvent extends ApplicationEvent {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程实例（业务类型 / 业务ID / 标题 / 发起人）
     */
    private final BizFlowInstance instance;

    /**
     * 本次激活的流程节点
     */
    private final BizFlowNode node;

    /**
     * 本次新创建的待办任务（会签/或签下每个审批人一条）
     */
    private final List<BizFlowTask> tasks;

    /**
     * 触发人ID：发起人 / 审批人 / 转办人，用于跳过给自己发通知
     */
    private final Long operatorId;

    public FlowTaskCreatedEvent(BizFlowInstance instance, BizFlowNode node, List<BizFlowTask> tasks, Long operatorId) {
        super(instance);
        this.instance = instance;
        this.node = node;
        this.tasks = tasks;
        this.operatorId = operatorId;
    }

    /**
     * 流程实例ID
     */
    public Long getInstanceId() {
        return instance.getInstanceId();
    }

    /**
     * 业务类型（流程标识，如 contractor）
     */
    public String getBusinessType() {
        return instance.getBusinessType();
    }

    /**
     * 业务ID（与 biz_flow_instance.business_id 对齐）
     */
    public String getBusinessId() {
        return instance.getBusinessId();
    }

    /**
     * 节点名称（用于拼装消息正文）
     */
    public String getNodeName() {
        return node != null ? node.getNodeName() : "";
    }

}
