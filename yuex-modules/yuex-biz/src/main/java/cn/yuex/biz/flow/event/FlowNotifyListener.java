package cn.yuex.biz.flow.event;

import cn.yuex.biz.flow.constant.FlowNotifyConstants;
import cn.yuex.biz.flow.domain.BizFlowInstance;
import cn.yuex.biz.flow.domain.BizFlowTask;
import cn.yuex.biz.flow.enums.FlowBusinessType;
import cn.yuex.biz.flow.enums.FlowInstanceStatus;
import cn.yuex.biz.mq.producer.BizMessageProducer;
import cn.yuex.common.core.enums.BizBusinessType;
import cn.yuex.common.core.enums.MessageType;
import cn.yuex.system.domain.SysMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.concurrent.RejectedExecutionException;

/**
 * 流程消息通知监听器（站内信）
 *
 * <p>负责把审批流的两类节点变成给人看的消息：</p>
 * <ul>
 *   <li>{@link FlowTaskCreatedEvent} → 「有新的待办」通知拿到待办的审批人</li>
 *   <li>{@link FlowStatusEvent} → 「审批通过 / 驳回」回告流程发起人</li>
 * </ul>
 *
 * <p>消息统一走 {@code BizMessageProducer}（MQ 异步），由消费侧落库 {@code sys_message} 并推送 SSE，
 * 本监听器不直接写库，以免通知的失败牵连审批事务。</p>
 *
 * <p><b>为什么用 AFTER_COMMIT</b>：通知是**不能回滚的副作用**。若在事务提交前把消息投出去，
 * 消费者可能先落了站内信、而后业务事务回滚，于是留下一条指向不存在待办的消息。</p>
 *
 * <p><b>为什么还要再异步一跳</b>：{@code @Lock4j} 的 order 是 {@code HIGHEST_PRECEDENCE}、
 * 事务 advisor 是 {@code LOWEST_PRECEDENCE}，锁在外事务在内，AFTER_COMMIT 回调执行时
 * **锁尚未释放**（{@code LockInterceptor} 的 release 在 {@code finally}）。
 * 若在这里直接发 MQ，broker 不可达时阻塞会全部落在锁内，同 instanceId 的并发审批 3 秒后拿到 503。
 * 因此监听器只做一次入队（微秒级），真正的发送与阻塞交给 Spring 的应用线程池。</p>
 *
 * <p><b>为什么直接用 Spring 的应用线程池而不自建</b>：{@code application.yml} 已配
 * {@code spring.task.execution.mode: force}，Spring Boot 因此<b>必定</b>注册
 * {@code applicationTaskExecutor}（该属性正是 {@code @ConditionalOnMissingBean(Executor.class)} 之外的
 * 第二个放行条件 —— 本项目已存在 {@code scheduledExecutorService} 这个 {@code Executor}，
 * 不配 {@code force} 时该 Bean 根本不会创建）。该池默认 core=8、<b>队列无界</b>、
 * {@code allow-core-thread-timeout=true}（空闲自动缩到 0），无界队列意味着 {@code execute()}
 * 既不阻塞也不回退到调用线程 —— 比自建池的 {@code CallerRunsPolicy} 更严格地满足「绝不阻塞锁」。
 * 另注意 {@code @Async}（操作日志、登录日志）也走这个池：Spring Boot 会自动注册一个
 * {@code AsyncConfigurer}，其 {@code getAsyncExecutor()} 即 {@code getBean("applicationTaskExecutor")}。</p>
 *
 * <p>异步化的连带约束：异步线程没有 Sa-Token 请求上下文，所以操作人ID 必须由事件携带
 * （见 {@link FlowStatusEvent#getOperatorId()}），不能在监听器里读 {@code LoginHelper}。</p>
 *
 * @author yuex
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FlowNotifyListener {

    /**
     * 消息生产者
     *
     * <p>⚠️ 该 Bean 带 {@code @ConditionalOnProperty(mq.enabled=true)}，MQ 关闭时不存在，
     * 声明成必需依赖会导致启动失败，故此处用 {@link ObjectProvider} 按需取用。</p>
     */
    private final ObjectProvider<BizMessageProducer> messageProducerProvider;

    /**
     * 通知执行器
     *
     * <p>即 Spring Boot 的 {@code applicationTaskExecutor}。类型必须写 {@link TaskExecutor} 而非
     * {@code Executor} / {@code ExecutorService}：容器里还有 {@code scheduledExecutorService}，
     * 按后两者注入都会出现两个候选。</p>
     */
    private final TaskExecutor notifyExecutor;

    /**
     * 新待办通知：节点激活时提醒拿到待办的审批人
     *
     * <p>覆盖「发起 → 第一节点」「审批完 → 下一节点」「驳回 → 中间节点」「重新提交」四个场景
     * （均由引擎的 {@code createTasks} 发布），以及转办。</p>
     *
     * @param event 待办任务创建事件
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onTaskCreated(FlowTaskCreatedEvent event) {
        dispatch(() -> doNotifyTaskCreated(event));
    }

    /**
     * 审批结果回告：流程通过 / 驳回时通知发起人
     *
     * <p>只回告终态且由他人触发的「通过 / 驳回」：</p>
     * <ul>
     *   <li>{@code RUNNING} 不回告 —— 发起、重新提交、驳回至中间节点都会以 RUNNING 发布事件，
     *       此时流程还在走，回告发起人没有意义</li>
     *   <li>{@code CANCELED} 不回告 —— {@code doCancel} 已限定「仅流程发起人本人可撤销」，
     *       回告等于给自己发消息</li>
     * </ul>
     *
     * @param event 流程状态变更事件
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onFlowStatus(FlowStatusEvent event) {
        dispatch(() -> doNotifyFlowStatus(event));
    }

    /**
     * 在新待办产生后通知各审批人（线程池中执行）
     *
     * @param event 待办任务创建事件
     */
    private void doNotifyTaskCreated(FlowTaskCreatedEvent event) {
        BizMessageProducer producer = messageProducerProvider.getIfAvailable();
        if (producer == null) {
            // 提到 warn：prod 的 logging.level 是 warn，用 info 会连「通知没发出去」这件事都看不到
            log.warn("MQ 未启用（mq.enabled=false），跳过待办通知：instanceId={}, nodeName={}",
                event.getInstanceId(), event.getNodeName());
            return;
        }
        BizFlowInstance instance = event.getInstance();
        Long initiatorId = instance.getInitiatorId();
        Long operatorId = event.getOperatorId();
        // 逐任务发送（不用 send(template, ids) 批量），让每条消息的 flowTaskId 精确对应各自的待办
        for (BizFlowTask task : event.getTasks()) {
            Long assigneeId = task.getAssigneeId();
            if (assigneeId == null) {
                continue;
            }
            // 只跳过「发起人给自己的单子发待办」这一种噪声场景。
            // 不能简化成「assigneeId == operatorId 就跳过」：同一人连续两级审批时
            // （两级都配了同一个部门负责人），第二级那条**真实的新待办**会被静默丢掉。
            if (assigneeId.equals(initiatorId) && assigneeId.equals(operatorId)) {
                continue;
            }
            SysMessage message = newFlowMessage(instance);
            message.setReceiveUserId(assigneeId);
            message.setTitle("【待办】" + instance.getTitle());
            message.setContent(String.format("您有新的审批任务：「%s」已流转至「%s」节点，请及时处理。",
                instance.getTitle(), event.getNodeName()));
            message.setFlowTaskId(task.getTaskId());
            message.setPcUrl(FlowNotifyConstants.FLOW_TODO_URL);
            message.setAppUrl(FlowNotifyConstants.FLOW_TODO_APP_URL);
            sendQuietly(producer, message);
        }
    }

    /**
     * 在流程终态后回告发起人（线程池中执行）
     *
     * @param event 流程状态变更事件
     */
    private void doNotifyFlowStatus(FlowStatusEvent event) {
        FlowInstanceStatus status = event.getStatus();
        if (status != FlowInstanceStatus.APPROVED && status != FlowInstanceStatus.REJECTED) {
            return;
        }
        BizFlowInstance instance = event.getInstance();
        Long initiatorId = instance.getInitiatorId();
        // 操作人即发起人时跳过（发起人本身也是审批人的场景）
        if (initiatorId == null || initiatorId.equals(event.getOperatorId())) {
            return;
        }
        BizMessageProducer producer = messageProducerProvider.getIfAvailable();
        if (producer == null) {
            log.warn("MQ 未启用（mq.enabled=false），跳过审批结果回告：instanceId={}, status={}",
                event.getInstanceId(), status.getCode());
            return;
        }
        SysMessage message = newFlowMessage(instance);
        message.setReceiveUserId(initiatorId);
        message.setPcUrl(FlowNotifyConstants.FLOW_INITIATED_URL);
        message.setAppUrl(FlowNotifyConstants.FLOW_INITIATED_APP_URL);
        if (FlowInstanceStatus.APPROVED == status) {
            message.setTitle("【审批通过】" + instance.getTitle());
            message.setContent(String.format("您发起的「%s」已审批通过。", instance.getTitle()));
        } else {
            message.setTitle("【审批驳回】" + instance.getTitle());
            message.setContent(String.format("您发起的「%s」已被驳回，请修改后重新发起。", instance.getTitle()));
        }
        sendQuietly(producer, message);
    }

    /**
     * 把通知任务交给执行器，避免阻塞 {@code @Lock4j} 临界区
     *
     * @param task 通知任务
     */
    private void dispatch(Runnable task) {
        try {
            notifyExecutor.execute(task);
        } catch (RejectedExecutionException e) {
            // 队列无界，正常不会因饱和被拒；能走到这里只有应用停机（上下文已 close、池已 shutdown）。
            // 此时通知发不出去属于预期内，记日志即可，不能让它冒泡打断正在提交的事务回调。
            // 注：ThreadPoolTaskExecutor 抛的是 TaskRejectedException，它是 RejectedExecutionException 的子类
            log.warn("流程通知执行器已关闭，本次通知丢弃：{}", e.getMessage());
        }
    }

    /**
     * 构建流程站内信并填好公共字段（接收人 / 标题 / 正文 / 跳转地址由调用方按场景补齐）
     *
     * @param instance 流程实例
     * @return 站内信
     */
    private SysMessage newFlowMessage(BizFlowInstance instance) {
        SysMessage message = new SysMessage();
        message.setMessageType(MessageType.FLOW.getCode());
        message.setBusinessType(toBizBusinessType(instance.getBusinessType()));
        message.setBusinessId(instance.getBusinessId());
        return message;
    }

    /**
     * 流程业务类型 → 站内信业务类型
     *
     * <p>两者口径不同：{@link FlowBusinessType} 的 code 是 {@code "contractor"} 这类流程标识，
     * 而 {@code sys_message.business_type} 走 {@link BizBusinessType}（{@code "1"} 承包商管理 / {@code "2"} 隐患排查）。</p>
     *
     * <p>⚠️ 未命中时显式返回空串而非 null：该列可空且默认值为 {@code '1'}，
     * 返回 null 会被 MyBatis-Plus 的 NOT_NULL 插入策略跳过该列，落库后取默认值 {@code '1'}，
     * 于是被错误显示成「承包商管理」。返回空串才能真的写入空值。</p>
     *
     * <p>用 debug 而非 warn：未配映射的业务类型每发一条消息都会命中一次，
     * 用 warn 会在日志里刷屏。</p>
     *
     * <p>先按 code 取枚举再 switch：{@code case} 标签要求编译期常量，枚举的 code 是构造参数用不了，
     * 直接 switch 字符串就得把 {@code "contractor"} 这类编码抄一遍，枚举改了这里不会跟着报错。
     * 另外这个 switch 表达式不带 default，**新增流程业务类型若不在此补映射会编译不过**，
     * 正好兜住「新增业务类型要同步改映射」这件事。多个业务类型同属一个大类时并列写在一个 case 里
     * （如「承包商审批」与「承包商人员入厂审批」都归「承包商管理」）。</p>
     *
     * @param flowBusinessType 流程业务类型（biz_flow_instance.business_type）
     * @return 站内信业务类型编码，未配置映射时返回空串
     */
    private String toBizBusinessType(String flowBusinessType) {
        FlowBusinessType flowType = FlowBusinessType.ofCode(flowBusinessType);
        if (flowType == null) {
            log.debug("流程业务类型[{}]未配置站内信业务类型映射，消息 business_type 置空", flowBusinessType);
            return "";
        }
        // TODO 新项目接入自己的流程业务类型后，在此按业务大类补 case 分支
        return switch (flowType) {
            case CONTRACTOR -> BizBusinessType.CONTRACTOR.getCode();
        };
    }

    /**
     * 发送通知，失败只记日志不抛出
     *
     * <p>通知是审批流程的附属动作，且本方法运行在事务**提交之后**，此时抛异常既回滚不了业务、
     * 又会让审批接口以失败告终，故有意吞掉发送异常并记完整错误日志
     * （对 CLAUDE.md「禁止吞异常」的一处故意豁免：消费侧另有重试与死信队列兜底）。</p>
     *
     * @param producer 消息生产者
     * @param message  待发送的站内信
     */
    private void sendQuietly(BizMessageProducer producer, SysMessage message) {
        try {
            producer.send(message);
        } catch (Exception e) {
            log.error("流程通知发送失败：receiveUserId={}, title={}", message.getReceiveUserId(), message.getTitle(), e);
        }
    }

}
