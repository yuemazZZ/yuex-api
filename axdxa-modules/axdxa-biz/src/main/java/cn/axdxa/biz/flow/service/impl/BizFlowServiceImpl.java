package cn.axdxa.biz.flow.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.json.JSONUtil;
import cn.axdxa.biz.flow.domain.BizFlowDefinition;
import cn.axdxa.biz.flow.domain.BizFlowHistory;
import cn.axdxa.biz.flow.domain.BizFlowInstance;
import cn.axdxa.biz.flow.domain.BizFlowNode;
import cn.axdxa.biz.flow.domain.BizFlowTask;
import cn.axdxa.biz.flow.domain.BizFlowTaskExt;
import cn.axdxa.biz.flow.domain.bo.BizFlowApproveBo;
import cn.axdxa.biz.flow.domain.bo.BizFlowRejectBo;
import cn.axdxa.biz.flow.domain.bo.BizFlowResubmitBo;
import cn.axdxa.biz.flow.domain.bo.BizFlowStartBo;
import cn.axdxa.biz.flow.domain.bo.BizFlowTaskExtBo;
import cn.axdxa.biz.flow.domain.bo.BizFlowTransferBo;
import cn.axdxa.biz.flow.domain.bo.FlowQueryBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowInstanceVo;
import cn.axdxa.biz.flow.domain.vo.BizFlowNodeVo;
import cn.axdxa.biz.flow.domain.vo.FlowTaskInfoVo;
import cn.axdxa.biz.flow.domain.vo.NextApproverVo;
import cn.axdxa.biz.flow.enums.ApproveMode;
import cn.axdxa.biz.flow.enums.ApproverType;
import cn.axdxa.biz.flow.enums.FlowInstanceStatus;
import cn.axdxa.biz.flow.enums.FlowNodeType;
import cn.axdxa.biz.flow.enums.FlowStatus;
import cn.axdxa.biz.flow.enums.HistoryAction;
import cn.axdxa.biz.flow.enums.TaskStatus;
import cn.axdxa.biz.flow.event.FlowStatusEvent;
import cn.axdxa.biz.flow.event.FlowTaskCreatedEvent;
import cn.axdxa.biz.flow.mapper.BizFlowDefinitionMapper;
import cn.axdxa.biz.flow.mapper.BizFlowHistoryMapper;
import cn.axdxa.biz.flow.mapper.BizFlowInstanceMapper;
import cn.axdxa.biz.flow.mapper.BizFlowNodeMapper;
import cn.axdxa.biz.flow.mapper.BizFlowTaskExtMapper;
import cn.axdxa.biz.flow.mapper.BizFlowTaskMapper;
import cn.axdxa.biz.flow.service.BizFlowService;
import cn.axdxa.biz.flow.service.FlowApproveValidator;
import cn.axdxa.common.core.constant.SystemConstants;
import cn.axdxa.common.core.domain.dto.UserDTO;
import cn.axdxa.common.core.enums.UserType;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.service.UserService;
import cn.axdxa.common.core.utils.MapstructUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.mybatis.helper.DataBaseHelper;
import cn.axdxa.common.satoken.utils.LoginHelper;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.expression.AccessException;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 审批流核心 Service 实现（发起/同意/驳回/转办，不区分 admin 与 client）
 *
 * @author axdxa
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class BizFlowServiceImpl implements BizFlowService {

    /**
     * SpEL 表达式解析器
     */
    private static final ExpressionParser SPEL_PARSER = new SpelExpressionParser();

    /**
     * 「由上一审批人指定审批人」的选择结果在流程变量中的 key 前缀（后接节点ID）
     *
     * <p>属引擎保留前缀：客户端传入的 variables 里带此前缀的键一律剥掉，
     * 否则发起时伪造一个键就能跳过上一审批人的指定。</p>
     */
    private static final String PICK_APPROVER_VAR_PREFIX = "pickApprover_";

    /**
     * 查看任意流程实例的权限标识（流程监控/管理端使用）
     */
    private static final String INSTANCE_VIEW_PERMISSION = "flow:flowInstance:query";

    /**
     * 流程实例列表权限（监控页只授了 list 未授 query 时，也允许查看链路/附件）
     */
    private static final String INSTANCE_LIST_PERMISSION = "flow:flowInstance:list";

    /**
     * 重新提交/重新审批的额外权限标识（非发起人代重走时使用）
     */
    private static final String INSTANCE_EDIT_PERMISSION = "flow:flowInstance:edit";

    private final BizFlowDefinitionMapper definitionMapper;
    private final BizFlowNodeMapper nodeMapper;
    private final BizFlowInstanceMapper instanceMapper;
    private final BizFlowTaskMapper taskMapper;
    private final BizFlowHistoryMapper historyMapper;
    private final BizFlowTaskExtMapper extMapper;
    private final UserService userService;
    private final ApplicationContext applicationContext;
    private final ApplicationEventPublisher applicationEventPublisher;

    /**
     * 同意前的业务放行校验器（按 businessType 各自过滤；没有对应业务时为空集合）
     */
    private final List<FlowApproveValidator> approveValidators;

    /**
     * 发起流程：创建实例并按条件生成初始链路
     */
    @Override
    @Lock4j(keys = {"#bo.businessType", "#bo.businessId"})
    @Transactional(rollbackFor = Exception.class)
    public Long start(BizFlowStartBo bo) {
        // 发起人：业务侧显式指定（业务自动发起的流程以业务侧发起人为准）优先；
        // 定时任务等非请求线程没有登录态，LoginHelper 会静默返回 null，
        // 此处兜底为超管，避免发起人留空导致「我的发起」查不到、撤销权限判空
        Long userId = bo.getInitiatorId() != null ? bo.getInitiatorId() : currentUserIdOrDefault();
        // 校验唯一性：一个业务类型 + 业务ID 恒等于一条流程实例，不区分状态。
        // 已驳回 / 已撤销一律由 resubmit 复用原实例重新提交，不得新建 —— 否则同一业务会出现多行实例，
        // 按业务定位实例（流程查看、待办）时会取到作废的历史行
        Long existCount = instanceMapper.selectCount(
            Wrappers.<BizFlowInstance>lambdaQuery()
                .eq(BizFlowInstance::getBusinessType, bo.getBusinessType())
                .eq(BizFlowInstance::getBusinessId, bo.getBusinessId()));
        if (existCount > 0) {
            throw new ServiceException("该业务已存在流程实例，请勿重复发起");
        }
        // 1. 加载启用的流程定义（取最大版本号，保证有新版时走新版）
        BizFlowDefinition definition = loadLatestEnabledDefinition(bo.getFlowKey());
        if (definition == null) {
            throw new ServiceException("流程定义不存在或已停用");
        }
        // 2. 加载流程节点（按 nodeSort 排序）
        List<BizFlowNode> nodes = loadNodes(definition.getDefinitionId());
        // 3. 创建流程实例（客户端变量先剥掉引擎保留前缀，见 sanitizeVariables）
        Map<String, Object> flowVars = sanitizeVariables(bo.getVariables());
        BizFlowInstance instance = new BizFlowInstance();
        instance.setDefinitionId(definition.getDefinitionId());
        instance.setBusinessType(bo.getBusinessType());
        instance.setBusinessId(bo.getBusinessId());
        instance.setTitle(bo.getTitle());
        instance.setInitiatorId(userId);
        instance.setStatus(FlowInstanceStatus.RUNNING.getCode());
        instance.setStartTime(new Date());
        instance.setVariables(JSONUtil.toJsonStr(flowVars));
        try {
            instanceMapper.insert(instance);
        } catch (DuplicateKeyException e) {
            // 并发发起由 @Lock4j + 唯一键双保险；唯一键冲突时转为业务提示，避免 500。
            // 注意 uk_business 不含 del_flag：历史上被逻辑删除的实例仍占着唯一键，
            // 业务主键复用同一 ID 会走到这里，提示里保留「含历史实例」的说明。
            throw new ServiceException("该业务已存在流程实例（含历史作废实例），请勿重复发起");
        }
        // 4. 按条件生成初始链路
        Map<String, Object> evalVars = buildEvalVariables(instance, flowVars);
        if (!generateChain(instance, nodes, Long.MIN_VALUE, evalVars)) {
            // 所有节点条件均不成立 / 没有可激活的审批节点时不能留下 0 待办的僵尸实例
            throw new ServiceException("流程链路为空，请检查流程定义的节点条件与审批人配置");
        }
        updateCurrentNodeIds(instance);
        instanceMapper.updateById(instance);
        // 5. 记录发起历史
        saveHistory(instance, null, null, HistoryAction.SUBMIT, userId, "发起流程");
        // 6. 发布流程发起事件
        applicationEventPublisher.publishEvent(new FlowStatusEvent(instance, FlowInstanceStatus.RUNNING, userId));
        return instance.getInstanceId();
    }

    /**
     * 同意审批：处理当前任务，并按条件重建下游链路
     */
    @Override
    @Lock4j(keys = {"#bo.instanceId"})
    @Transactional(rollbackFor = Exception.class)
    public void approve(BizFlowApproveBo bo) {
        Long userId = LoginHelper.getUserId();
        BizFlowTask task = checkPendingTask(bo.getTaskId(), userId);
        // 实例一律以任务所属实例为准：客户端传入的 instanceId 只用于锁键与交叉校验，
        // 不能作为定位依据（否则可用 A 的任务改 B 的实例，见 transfer 的一致性校验）
        BizFlowInstance instance = instanceMapper.selectById(task.getInstanceId());
        if (instance == null) {
            throw new ServiceException("流程实例不存在");
        }
        if (!Objects.equals(instance.getInstanceId(), bo.getInstanceId())) {
            throw new ServiceException("任务不属于该流程实例");
        }
        assertInstanceRunning(instance);
        BizFlowNode node = nodeMapper.selectById(task.getNodeId());
        if (node == null) {
            throw new ServiceException("当前节点不存在，流程配置异常，请联系管理员处理");
        }
        // 0. 业务放行校验：如「该任务下还有条目没逐条同意/驳回」时不允许点确定
        validateBeforeApprove(instance, task, node, bo);
        // 1. 当前任务 → 已通过
        task.setStatus(TaskStatus.APPROVED.getCode());
        task.setCommentContent(bo.getComment());
        task.setHandleTime(new Date());
        taskMapper.updateById(task);
        // 1.1 保存审批拓展数据
        saveTaskExts(task.getTaskId(), bo.getTaskExts());
        // 2. 单人/或签：一人通过后，同节点其余待办 → 已跳过（避免残留待办重复推进）
        handleNonAllSiblings(task, node.getApproveMode());
        // 3. 会签：需全部通过才继续，否则等待
        if (!isNodeCompleted(instance.getInstanceId(), task.getNodeId(), node.getApproveMode())) {
            // 等待其他会签人时也要接住本次提交的流程变量（否则该审批人的修改在最终推进时丢失）
            Map<String, Object> waitingVars = loadFlowVariables(instance);
            waitingVars.putAll(sanitizeVariables(bo.getVariables()));
            instance.setVariables(JSONUtil.toJsonStr(waitingVars));
            updateCurrentNodeIds(instance);
            instanceMapper.updateById(instance);
            return;
        }
        // 4. 合并并持久化流程变量（客户端变量先剥掉引擎保留前缀，指定结果只能由服务端写入）
        Map<String, Object> flowVars = loadFlowVariables(instance);
        flowVars.putAll(sanitizeVariables(bo.getVariables()));
        // 5. 下一节点若由本级审批人指定：校验候选池并写入选择结果，随后建链时据此取人
        long currentSort = node.getNodeSort();
        List<BizFlowNode> nodes = loadNodes(instance.getDefinitionId());
        Map<String, Object> evalVars = buildEvalVariables(instance, flowVars);
        resolvePickAssignee(nodes, currentSort, evalVars, flowVars, bo);
        // 指定结果写进 flowVars 之后重建求值变量，generateChain 才读得到
        evalVars = buildEvalVariables(instance, flowVars);
        instance.setVariables(JSONUtil.toJsonStr(flowVars));
        // 6. 重建下游链路（删除旧的未到达任务，按当前变量重新生成）
        clearDownstream(instance, currentSort);
        boolean hasNext = generateChain(instance, nodes, currentSort, evalVars);
        if (!hasNext) {
            // 无后续节点 → 流程结束
            instance.setStatus(FlowInstanceStatus.APPROVED.getCode());
            instance.setEndTime(new Date());
            instance.setCurrentNodeIds("");
        } else {
            updateCurrentNodeIds(instance);
        }
        instanceMapper.updateById(instance);
        // 6. 记录通过历史
        saveHistory(instance, task, node, HistoryAction.APPROVE, userId, bo.getComment());
        // 7. 流程通过事件（仅当流程整体通过时）
        if (FlowInstanceStatus.APPROVED.getCode().equals(instance.getStatus())) {
            applicationEventPublisher.publishEvent(new FlowStatusEvent(instance, FlowInstanceStatus.APPROVED, userId));
        }
    }

    /**
     * 驳回：驳回至任意目标节点
     */
    @Override
    @Lock4j(keys = {"#bo.instanceId"})
    @Transactional(rollbackFor = Exception.class)
    public void reject(BizFlowRejectBo bo) {
        Long userId = LoginHelper.getUserId();
        BizFlowTask task = checkPendingTask(bo.getTaskId(), userId);
        // 实例以任务所属实例为准，并与客户端传入值交叉校验（与 approve 同一口径）
        BizFlowInstance instance = instanceMapper.selectById(task.getInstanceId());
        if (instance == null) {
            throw new ServiceException("流程实例不存在");
        }
        if (!Objects.equals(instance.getInstanceId(), bo.getInstanceId())) {
            throw new ServiceException("任务不属于该流程实例");
        }
        assertInstanceRunning(instance);
        BizFlowNode currentNode = nodeMapper.selectById(task.getNodeId());
        if (currentNode == null) {
            throw new ServiceException("当前节点不存在，流程配置异常，请联系管理员处理");
        }
        BizFlowNode targetNode = nodeMapper.selectById(bo.getTargetNodeId());
        if (targetNode == null) {
            throw new ServiceException("目标节点不存在");
        }
        // 目标节点必须是本流程定义中当前节点之前的开始/审批节点
        // 前端下拉已过滤，此处兜住绕过页面直调接口的情况（往前跳会跳过中间审批人，跨定义会串链路）
        if (!currentNode.getDefinitionId().equals(targetNode.getDefinitionId())
            || targetNode.getNodeSort() >= currentNode.getNodeSort()
            || !(FlowNodeType.START.getCode().equals(targetNode.getNodeType())
                 || FlowNodeType.APPROVAL.getCode().equals(targetNode.getNodeType()))) {
            throw new ServiceException("驳回目标节点不合法");
        }
        // 1. 当前任务 → 已驳回
        task.setStatus(TaskStatus.REJECTED.getCode());
        task.setCommentContent(bo.getComment());
        task.setHandleTime(new Date());
        taskMapper.updateById(task);
        // 1.1 保存审批拓展数据
        saveTaskExts(task.getTaskId(), bo.getTaskExts());
        // 1.2 处理同节点其余待办任务（会签→已撤销，单人/或签→已跳过），保证同一节点只有一次驳回
        handleRejectSiblings(task, currentNode.getApproveMode());
        // 2. 删除下游任务
        long currentSort = currentNode.getNodeSort();
        clearDownstream(instance, currentSort);
        // 3. 按目标节点类型处理：驳回至开始节点 → 终止流程；驳回至审批节点 → 重新生成待办
        if (FlowNodeType.START.getCode().equals(targetNode.getNodeType())) {
            // 驳回至开始节点：退回发起人，流程终止
            instance.setStatus(FlowInstanceStatus.REJECTED.getCode());
            instance.setEndTime(new Date());
            instance.setCurrentNodeIds("");
            instanceMapper.updateById(instance);
        } else {
            // 驳回至审批节点：重新生成待办任务（重新解析审批人）
            Map<String, Object> flowVars = loadFlowVariables(instance);
            List<Long> approvers = resolveApprovers(targetNode, buildEvalVariables(instance, flowVars));
            if (approvers.isEmpty()) {
                throw new ServiceException(isPick(targetNode)
                    ? "目标节点[" + targetNode.getNodeName() + "]的审批人需由上一审批人指定，请选择其它节点"
                    : "目标节点[" + targetNode.getNodeName() + "]未配置审批人");
            }
            createTasks(instance, targetNode, approvers, TaskStatus.PENDING);
            updateCurrentNodeIds(instance);
            instanceMapper.updateById(instance);
        }
        // 4. 记录驳回历史（from → to）
        saveHistory(instance, task, currentNode, HistoryAction.REJECT, userId, bo.getComment(),
            currentNode != null ? currentNode.getNodeId() : null, bo.getTargetNodeId());
        // 5. 发布流程状态事件，状态按实例实际状态派生：
        //    驳回至开始节点 → 实例已是 REJECTED；驳回至中间审批节点 → 实例仍为 RUNNING（已重新生成待办）
        FlowInstanceStatus eventStatus = FlowInstanceStatus.REJECTED.getCode().equals(instance.getStatus())
            ? FlowInstanceStatus.REJECTED : FlowInstanceStatus.RUNNING;
        applicationEventPublisher.publishEvent(new FlowStatusEvent(instance, eventStatus, userId));
    }

    /**
     * 判断业务是否已存在流程实例
     *
     * <p>引擎保证同一「业务类型 + 业务主键」恒等于一条实例：已驳回 / 已撤销均由
     * {@link #resubmit(BizFlowResubmitBo)} 复用原实例重新提交，不新建。
     * 业务侧据此决定走发起还是重新提交。</p>
     *
     * @param businessType 业务类型
     * @param businessId   业务主键ID
     * @return 是否已存在流程实例
     */
    @Override
    public boolean existsByBusiness(String businessType, String businessId) {
        return instanceMapper.selectCount(
            Wrappers.<BizFlowInstance>lambdaQuery()
                .eq(BizFlowInstance::getBusinessType, businessType)
                .eq(BizFlowInstance::getBusinessId, businessId)) > 0;
    }

    /**
     * 重新提交：驳回至开始节点、或流程被撤销后，复用原实例重新生成链路
     *
     * <p>不限原发起人，谁重走发起权即归谁 —— 语义与连带后果见 {@link #doRestart}。</p>
     */
    @Override
    @Lock4j(keys = {"#bo.businessType", "#bo.businessId"})
    @Transactional(rollbackFor = Exception.class)
    public void resubmit(BizFlowResubmitBo bo) {
        // 已驳回，或已撤销 —— 撤销即作废，复用原实例重走链路
        BizFlowInstance instance = locateRestartableInstance(bo,
            FlowInstanceStatus.REJECTED, FlowInstanceStatus.CANCELED);
        if (instance == null) {
            throw new ServiceException("未找到可重新提交的流程，仅已驳回或已撤销的流程可重新提交");
        }
        checkRestartPermission(instance, bo);
        doRestart(instance, bo, "重新提交");
    }

    /**
     * 重新审批：业务数据在流程通过后发生变更时，复用原实例重走一轮审批
     *
     * <p>同 {@link #resubmit}，不限原发起人，谁重走发起权即归谁。</p>
     */
    @Override
    @Lock4j(keys = {"#bo.businessType", "#bo.businessId"})
    @Transactional(rollbackFor = Exception.class)
    public void reApprove(BizFlowResubmitBo bo) {
        BizFlowInstance instance = locateRestartableInstance(bo, FlowInstanceStatus.APPROVED);
        if (instance == null) {
            throw new ServiceException("未找到可重新审批的流程，仅已通过的流程可在业务数据变更后重新审批");
        }
        checkRestartPermission(instance, bo);
        doRestart(instance, bo, "变更后重新审批");
    }

    /**
     * 重走权限校验：HTTP 调用只允许「当前发起人本人」或持有流程实例编辑权限的管理员；
     * 服务端内部显式指定 initiatorId 的场景（定时任务/业务自动重走）不做此限制。
     *
     * <p>管理员代重走时把 initiatorId 固定为原发起人，避免发起权被悄悄转移
     * （发起权转移会连带改「我的发起」归属、结果回告对象与撤销权）。</p>
     *
     * @param instance 待重走的流程实例
     * @param bo       重走入参
     */
    private void checkRestartPermission(BizFlowInstance instance, BizFlowResubmitBo bo) {
        if (bo.getInitiatorId() != null) {
            return;
        }
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            // 非请求线程（定时任务）没有登录态，沿用引擎原有兜底
            return;
        }
        if (Objects.equals(userId, instance.getInitiatorId())) {
            return;
        }
        if (StpUtil.hasPermission(INSTANCE_EDIT_PERMISSION)) {
            bo.setInitiatorId(instance.getInitiatorId());
            return;
        }
        throw new ServiceException("仅流程发起人可重新提交/重新审批");
    }

    /**
     * 定位可复用重走的流程实例（同一「业务类型 + 业务主键」恒等于一条实例，取其中状态命中最新的一条）
     *
     * @param bo       重走入参（业务类型 + 业务主键）
     * @param statuses 允许重走的实例状态
     * @return 命中的流程实例；未命中返回 null
     */
    private BizFlowInstance locateRestartableInstance(BizFlowResubmitBo bo, FlowInstanceStatus... statuses) {
        return instanceMapper.selectOne(
            Wrappers.<BizFlowInstance>lambdaQuery()
                .eq(BizFlowInstance::getBusinessType, bo.getBusinessType())
                .eq(BizFlowInstance::getBusinessId, bo.getBusinessId())
                .in(BizFlowInstance::getStatus,
                    Arrays.stream(statuses).map(FlowInstanceStatus::getCode).toList())
                .orderByDesc(BizFlowInstance::getInstanceId)
                .last("limit 1"));
    }

    /**
     * 加载指定流程标识下版本号最大的启用流程定义
     *
     * @param flowKey 流程标识
     * @return 最新启用版本；没有启用版本时返回 null
     */
    private BizFlowDefinition loadLatestEnabledDefinition(String flowKey) {
        return definitionMapper.selectOne(
            Wrappers.<BizFlowDefinition>lambdaQuery()
                .eq(BizFlowDefinition::getFlowKey, flowKey)
                .eq(BizFlowDefinition::getStatus, FlowStatus.ENABLED.getCode())
                .orderByDesc(BizFlowDefinition::getVersion)
                .last("limit 1"));
    }

    /**
     * 重走时若该流程标识已有更新的启用版本，返回新版本定义ID，否则沿用实例上的
     *
     * <p>原定义行若已不存在（被删），无从取 {@code flowKey}，只能沿用实例上的值。</p>
     *
     * @param instance 待重走的流程实例
     * @return 本次重走使用的流程定义ID
     */
    private Long resolveNewerDefinitionId(BizFlowInstance instance) {
        BizFlowDefinition current = definitionMapper.selectById(instance.getDefinitionId());
        if (current == null) {
            return instance.getDefinitionId();
        }
        BizFlowDefinition latest = loadLatestEnabledDefinition(current.getFlowKey());
        if (latest == null || latest.getVersion() <= current.getVersion()) {
            return instance.getDefinitionId();
        }
        return latest.getDefinitionId();
    }

    /**
     * 复用原实例重走审批链路（重新提交 / 变更后重新审批共用）
     *
     * <p>发起权转移 → 逻辑删除上一轮任务 → 覆盖标题与流程变量 → 状态置回进行中 → 按最新启用的定义重建链路 →
     * 记录历史 → 发布流程发起事件（由 {@code FlowStatusListener} 把业务状态回写为「审批中」）。</p>
     *
     * <p><b>发起人判定</b>：HTTP 调用仅当前发起人本人，或持有 {@code flow:flowInstance:edit} 的管理员
     * （管理员代重走时保持原发起人，避免发起权被悄悄转移）；服务端内部显式指定
     * {@link BizFlowResubmitBo#getInitiatorId() initiatorId} 的场景（业务自动重走/定时任务）以指定值为准，
     * 可用于「业务侧固定发起人」。发起人一旦变化，审批链按新发起人重算（条件表达式引用的 {@code initiatorId} 变了）、
     * 该实例从「我的发起」列表迁到新发起人名下、结果回告与新待办提醒都发给新发起人、撤销权一并转移。
     * 历史不清洗：{@code biz_flow_history} 只增不改，上一轮的 {@code SUBMIT} 仍记原发起人，
     * 本轮 {@code RESUBMIT} 记重走者，换人痕迹可查。</p>
     *
     * <p>流程定义按最新启用版本取（与 {@link #start} 同一口径）：重走的是全新一轮，上一轮走过的
     * 节点不构成约束，故该流程标识已有更新的启用版本时切到新版本，实例的 {@code definitionId}
     * 随之改写。在途实例（进行中）走不到这里，中途改定义不影响它。</p>
     *
     * @param instance 待重走的流程实例（状态已校验）
     * @param bo       重走入参
     * @param actionLabel 动作中文名，用于流程历史记录（如「重新提交」）
     */
    private void doRestart(BizFlowInstance instance, BizFlowResubmitBo bo, String actionLabel) {
        // 业务侧显式指定的发起人（业务自动发起的流程以业务侧发起人为准）优先，否则归当前操作人；
        // 定时任务重走时同样没有登录态，兜底为超管（同 start）
        Long userId = bo.getInitiatorId() != null ? bo.getInitiatorId() : currentUserIdOrDefault();
        // 1. 谁重走，发起权即归谁（换人重走 = 发起人一并转移）
        //    赋值须在建链之前：generateChain 经 buildEvalVariables 取 initiatorId 求值审批人条件，
        //    与实例字段保持一致才不会出现「链路按 A 算、实例记 B」的错位
        instance.setInitiatorId(userId);
        // 2. 逻辑删除上一轮任务：链路重建后 chain() 只展示本轮
        List<BizFlowTask> oldTasks = taskMapper.selectList(
            Wrappers.<BizFlowTask>lambdaQuery().eq(BizFlowTask::getInstanceId, instance.getInstanceId()));
        if (!oldTasks.isEmpty()) {
            taskMapper.deleteByIds(oldTasks.stream().map(BizFlowTask::getTaskId).collect(Collectors.toList()));
        }
        // 3. 覆盖标题与流程变量（本次提交的表单数据，整体替换）
        if (StringUtils.isNotBlank(bo.getTitle())) {
            instance.setTitle(bo.getTitle());
        }
        // 3.1 流程变量：本次提交则整体替换，否则沿用上一轮；无论哪种都要清掉「指定审批人」结果 ——
        //     上一轮的 pickApprover_* 不能让本轮绕过「由上一审批人指定」的设计
        Map<String, Object> restartVars = bo.getVariables() != null
            ? sanitizeVariables(bo.getVariables())
            : loadFlowVariables(instance);
        restartVars.keySet().removeIf(key -> key != null && key.startsWith(PICK_APPROVER_VAR_PREFIX));
        instance.setVariables(JSONUtil.toJsonStr(restartVars));
        // 4. 重置实例为进行中，重新生成链路
        instance.setStatus(FlowInstanceStatus.RUNNING.getCode());
        instance.setEndTime(null);
        instance.setCurrentNodeIds("");
        // 重走是新的一轮，发起时间随之刷新（列表按 start_time 排序，「我的发起」不会沉到旧位置）
        instance.setStartTime(new Date());
        // 4.1 流程定义有更新的启用版本时切到新版（必须在建链前改写，建链与落库都按新定义）
        instance.setDefinitionId(resolveNewerDefinitionId(instance));
        Map<String, Object> flowVars = loadFlowVariables(instance);
        if (!generateChain(instance, loadNodes(instance.getDefinitionId()), Long.MIN_VALUE, buildEvalVariables(instance, flowVars))) {
            throw new ServiceException("流程链路为空，请检查流程定义的节点条件与审批人配置");
        }
        updateCurrentNodeIds(instance);
        instanceMapper.updateById(instance);
        // 4.2 显式清空结束时间：全局 updateStrategy=NOT_NULL，null 字段不进 SET，
        //     仅靠上面的 setEndTime(null) 会在库里留下上一轮的结束时间
        instanceMapper.update(null, Wrappers.<BizFlowInstance>lambdaUpdate()
            .eq(BizFlowInstance::getInstanceId, instance.getInstanceId())
            .set(BizFlowInstance::getEndTime, null));
        // 5. 记录重走历史（重新提交与变更后重新审批共用 RESUBMIT）
        saveHistory(instance, null, null, HistoryAction.RESUBMIT, userId, actionLabel);
        // 6. 发布流程发起事件
        applicationEventPublisher.publishEvent(new FlowStatusEvent(instance, FlowInstanceStatus.RUNNING, userId));
    }

    /**
     * 转办：将待办任务转交给他人
     */
    @Override
    @Lock4j(keys = {"#bo.instanceId"})
    @Transactional(rollbackFor = Exception.class)
    public void transfer(BizFlowTransferBo bo) {
        Long userId = LoginHelper.getUserId();
        BizFlowTask task = checkPendingTask(bo.getTaskId(), userId);
        BizFlowInstance instance = instanceMapper.selectById(task.getInstanceId());
        if (instance == null) {
            throw new ServiceException("流程实例不存在");
        }
        // 任务与实例必须匹配：否则可用「A 实例的 ID 上锁 + B 实例的任务」绕过下面的转办范围校验
        if (!Objects.equals(instance.getInstanceId(), task.getInstanceId())
            || !Objects.equals(instance.getInstanceId(), bo.getInstanceId())) {
            throw new ServiceException("任务不属于该流程实例");
        }
        assertInstanceRunning(instance);
        // 0. 转办目标校验：不能转给自己，且必须是存在且启用的本企业账号（散户账号登不进管理端，发起人可转）
        validateTransferTarget(userId, bo.getAssigneeId());
        BizFlowNode node = nodeMapper.selectById(task.getNodeId());
        if (node == null) {
            throw new ServiceException("当前节点不存在，流程配置异常，请联系管理员处理");
        }
        // 1. 原任务 → 已转办，记录原处理人
        task.setStatus(TaskStatus.TRANSFERRED.getCode());
        task.setOriginalAssigneeId(task.getAssigneeId());
        task.setCommentContent(bo.getComment());
        task.setHandleTime(new Date());
        taskMapper.updateById(task);
        // 1.1 保存审批拓展数据（关联原任务）
        saveTaskExts(task.getTaskId(), bo.getTaskExts());
        // 2. 生成新待办任务给转办人
        BizFlowTask newTask = new BizFlowTask();
        newTask.setInstanceId(task.getInstanceId());
        newTask.setNodeId(task.getNodeId());
        newTask.setNodeSort(task.getNodeSort());
        newTask.setAssigneeId(bo.getAssigneeId());
        newTask.setCandidateIds(task.getCandidateIds());
        newTask.setParentTaskId(task.getTaskId());
        newTask.setStatus(TaskStatus.PENDING.getCode());
        newTask.setAssignTime(new Date());
        taskMapper.insert(newTask);
        // 2.0 业务侧的转办回调：把业务表中「这个节点的人」换成接手人（如业务表把各节点签署人各存一列）
        for (FlowApproveValidator validator : approveValidators) {
            if (validator.supports(instance.getBusinessType())) {
                validator.afterTransfer(instance, task, bo.getAssigneeId());
            }
        }
        // 2.1 通知被转办人（转办产生的待办不走 createTasks，故此处单独发事件）
        publishTaskCreated(instance, node, List.of(newTask), userId);
        // 3. 记录转办历史
        saveHistory(instance, task, node, HistoryAction.TRANSFER, userId, bo.getComment());
    }

    /**
     * 撤销流程：流程实例状态置为已撤销
     */
    @Override
    @Lock4j(keys = {"#instanceId"})
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long instanceId) {
        Long userId = LoginHelper.getUserId();
        BizFlowInstance instance = instanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new ServiceException("流程实例不存在");
        }
        doCancel(instance, userId);
    }

    /**
     * 执行撤销流程
     */
    private void doCancel(BizFlowInstance instance, Long userId) {
        // 仅流程发起人本人可撤销
        if (!userId.equals(instance.getInitiatorId())) {
            throw new ServiceException("仅流程发起人可撤销流程");
        }
        // 仅进行中或已驳回（驳回至开始）的流程可撤销
        if (!FlowInstanceStatus.RUNNING.getCode().equals(instance.getStatus())
            && !FlowInstanceStatus.REJECTED.getCode().equals(instance.getStatus())) {
            throw new ServiceException("仅进行中或已驳回的流程可撤销");
        }
        // 1. 实例状态置为已撤销，并清空当前节点（否则已撤销实例仍显示「当前节点」）
        instance.setStatus(FlowInstanceStatus.CANCELED.getCode());
        instance.setEndTime(new Date());
        instance.setCurrentNodeIds("");
        instanceMapper.updateById(instance);
        // 2. 撤销当前待办与预生成的未到达任务（未到达任务不清理会永远留在链路里）
        List<BizFlowTask> tasks = taskMapper.selectList(
            Wrappers.<BizFlowTask>lambdaQuery()
                .eq(BizFlowTask::getInstanceId, instance.getInstanceId())
                .in(BizFlowTask::getStatus, TaskStatus.PENDING.getCode(), TaskStatus.NOT_REACHED.getCode()));
        for (BizFlowTask task : tasks) {
            task.setStatus(TaskStatus.CANCELED.getCode());
            task.setHandleTime(new Date());
            taskMapper.updateById(task);
        }
        // 3. 记录撤销历史
        saveHistory(instance, null, null, HistoryAction.CANCEL, userId, "撤销流程");
        // 4. 发布流程撤销事件
        applicationEventPublisher.publishEvent(new FlowStatusEvent(instance, FlowInstanceStatus.CANCELED, userId));
    }

    /**
     * 查询某用户在某业务上的当前待办任务
     */
    @Override
    public BizFlowTask queryPendingTask(String businessType, String businessId, Long userId) {
        if (userId == null) {
            return null;
        }
        BizFlowInstance instance = instanceMapper.selectOne(
            Wrappers.<BizFlowInstance>lambdaQuery()
                .eq(BizFlowInstance::getBusinessType, businessType)
                .eq(BizFlowInstance::getBusinessId, businessId)
                .orderByDesc(BizFlowInstance::getInstanceId)
                .last("limit 1"));
        if (instance == null) {
            return null;
        }
        // 或签任务的候选人存在 candidateIds 逗号串里，无法在 SQL 里直接比对，故取回待办后内存过滤
        return taskMapper.selectList(Wrappers.<BizFlowTask>lambdaQuery()
                .eq(BizFlowTask::getInstanceId, instance.getInstanceId())
                .eq(BizFlowTask::getStatus, TaskStatus.PENDING.getCode()))
            .stream().filter(task -> isAssignee(task, userId)).findFirst().orElse(null);
    }

    /**
     * 查询某业务的流程实例状态
     */
    @Override
    public String queryInstanceStatus(String businessType, String businessId) {
        BizFlowInstance instance = instanceMapper.selectOne(
            Wrappers.<BizFlowInstance>lambdaQuery()
                .select(BizFlowInstance::getStatus)
                .eq(BizFlowInstance::getBusinessType, businessType)
                .eq(BizFlowInstance::getBusinessId, businessId)
                .orderByDesc(BizFlowInstance::getInstanceId)
                .last("limit 1"));
        return instance == null ? null : instance.getStatus();
    }

    /**
     * 查询某业务的流程实例ID
     */
    @Override
    public Long queryInstanceId(String businessType, String businessId) {
        BizFlowInstance instance = instanceMapper.selectOne(
            Wrappers.<BizFlowInstance>lambdaQuery()
                .select(BizFlowInstance::getInstanceId)
                .eq(BizFlowInstance::getBusinessType, businessType)
                .eq(BizFlowInstance::getBusinessId, businessId)
                .orderByDesc(BizFlowInstance::getInstanceId)
                .last("limit 1"));
        return instance == null ? null : instance.getInstanceId();
    }

    /**
     * 我的待办分页列表
     */
    @Override
    public TableDataInfo<FlowTaskInfoVo> todoPage(FlowQueryBo bo, PageQuery pageQuery) {
        Long userId = LoginHelper.getUserId();
        Page<BizFlowTask> page = taskMapper.selectPage(pageQuery.build(),
            Wrappers.<BizFlowTask>lambdaQuery()
                .eq(BizFlowTask::getAssigneeId, userId)
                .eq(BizFlowTask::getStatus, TaskStatus.PENDING.getCode())
                .apply(StringUtils.isNotBlank(bo.getBusinessType()),
                    "instance_id IN (SELECT instance_id FROM biz_flow_instance WHERE business_type = {0} AND del_flag = '0')",
                    bo.getBusinessType())
                .apply(StringUtils.isNotBlank(bo.getTitle()),
                    "instance_id IN (SELECT instance_id FROM biz_flow_instance WHERE title LIKE CONCAT('%', {0}, '%') AND del_flag = '0')",
                    bo.getTitle())
                .orderByDesc(BizFlowTask::getAssignTime));
        return new TableDataInfo<>(toTaskInfoVos(page.getRecords()), page.getTotal());
    }

    /**
     * 我的已办分页列表
     */
    @Override
    public TableDataInfo<FlowTaskInfoVo> donePage(FlowQueryBo bo, PageQuery pageQuery) {
        Long userId = LoginHelper.getUserId();
        Page<BizFlowTask> page = taskMapper.selectPage(pageQuery.build(),
            Wrappers.<BizFlowTask>lambdaQuery()
                .eq(BizFlowTask::getAssigneeId, userId)
                .in(BizFlowTask::getStatus, TaskStatus.APPROVED.getCode(), TaskStatus.REJECTED.getCode(),
                    TaskStatus.TRANSFERRED.getCode(), TaskStatus.CANCELED.getCode())
                .apply(StringUtils.isNotBlank(bo.getBusinessType()),
                    "instance_id IN (SELECT instance_id FROM biz_flow_instance WHERE business_type = {0} AND del_flag = '0')",
                    bo.getBusinessType())
                .apply(StringUtils.isNotBlank(bo.getTitle()),
                    "instance_id IN (SELECT instance_id FROM biz_flow_instance WHERE title LIKE CONCAT('%', {0}, '%') AND del_flag = '0')",
                    bo.getTitle())
                .orderByDesc(BizFlowTask::getHandleTime));
        return new TableDataInfo<>(toTaskInfoVos(page.getRecords()), page.getTotal());
    }

    /**
     * 我的发起分页列表（当前用户发起过、或仍在发起人名下的流程实例）
     *
     * <p>含「历史发起人」：换人重走（见 {@link #doRestart}）会把实例的 {@code initiatorId} 改写为
     * 重走者，仅按 initiatorId 过滤会让原发起人凭空丢掉这条记录 —— 故取「当前发起人」与
     * 「曾在任一轮发起过」的并集，历史依据是 {@code biz_flow_history} 里的
     * {@code submit} / {@code resubmit} 记录（该表只增不改，换人痕迹永久留存）。</p>
     *
     * <p>可撤销性不在这里过滤：列表出的是「与我有关」，撤销由 {@link #doCancel} 限定当前发起人，
     * 前端也据此隐藏按钮。</p>
     *
     * <p>两个来源必须走 UNION 手写分页（见 {@link BizFlowInstanceMapper#selectInitiatedPage}）：
     * 写成 {@code initiator_id = ? OR EXISTS (...)} 会让主表的 idx_initiator 失效，
     * 退化成实例表全扫 + filesort。</p>
     */
    @Override
    public TableDataInfo<BizFlowInstanceVo> initiatedPage(FlowQueryBo bo, PageQuery pageQuery) {
        Long userId = LoginHelper.getUserId();
        Page<BizFlowInstanceVo> page = instanceMapper.selectInitiatedPage(pageQuery.build(), userId,
            StringUtils.trimToNull(bo.getBusinessType()),
            StringUtils.trimToNull(bo.getTitle()),
            StringUtils.trimToNull(bo.getStatus()),
            bo.getBeginTime(),
            bo.getEndTime(),
            HistoryAction.SUBMIT.getCode(), HistoryAction.RESUBMIT.getCode());
        List<BizFlowInstanceVo> voList = page.getRecords();
        // 补充流程定义名称与当前节点名称（发起人昵称由 VO 上的 @Translation 在序列化时填充）
        fillInstanceExt(voList);
        return new TableDataInfo<>(voList, page.getTotal());
    }

    /**
     * 补充流程定义名称与当前节点名称（我的发起列表展示用）
     */
    private void fillInstanceExt(List<BizFlowInstanceVo> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        // 流程定义名称
        Set<Long> definitionIds = list.stream()
            .map(BizFlowInstanceVo::getDefinitionId)
            .filter(id -> id != null)
            .collect(Collectors.toSet());
        if (!definitionIds.isEmpty()) {
            Map<Long, String> flowNameMap = definitionMapper.selectBatchIds(definitionIds).stream()
                .collect(Collectors.toMap(BizFlowDefinition::getDefinitionId, BizFlowDefinition::getFlowName));
            list.forEach(vo -> vo.setFlowName(flowNameMap.get(vo.getDefinitionId())));
        }
        // 当前节点名称
        Set<Long> nodeIds = new HashSet<>();
        list.forEach(vo -> {
            if (StringUtils.isNotBlank(vo.getCurrentNodeIds())) {
                Arrays.stream(vo.getCurrentNodeIds().split(","))
                    .map(String::trim)
                    .filter(StringUtils::isNotBlank)
                    .forEach(id -> nodeIds.add(Long.valueOf(id)));
            }
        });
        if (!nodeIds.isEmpty()) {
            Map<Long, String> nodeNameMap = nodeMapper.selectBatchIds(nodeIds).stream()
                .collect(Collectors.toMap(BizFlowNode::getNodeId, BizFlowNode::getNodeName));
            list.forEach(vo -> {
                if (StringUtils.isNotBlank(vo.getCurrentNodeIds())) {
                    vo.setCurrentNodeNames(Arrays.stream(vo.getCurrentNodeIds().split(","))
                        .map(String::trim)
                        .filter(StringUtils::isNotBlank)
                        .map(id -> nodeNameMap.getOrDefault(Long.valueOf(id), ""))
                        .filter(StringUtils::isNotBlank)
                        .distinct()
                        .collect(Collectors.joining("、")));
                }
            });
        }
    }

    /**
     * 可驳回的目标节点列表（当前节点之前的审批节点）
     */
    @Override
    public List<BizFlowNodeVo> rejectTargets(Long taskId) {
        // 只允许当前任务处理人查看可驳回节点（原实现只按 taskId 查，任意登录用户可枚举别人的任务）
        BizFlowTask task = checkPendingTask(taskId, LoginHelper.getUserId());
        BizFlowNode currentNode = nodeMapper.selectById(task.getNodeId());
        if (currentNode == null) {
            return Collections.emptyList();
        }
        List<BizFlowNode> nodes = nodeMapper.selectList(
            Wrappers.<BizFlowNode>lambdaQuery()
                .eq(BizFlowNode::getDefinitionId, currentNode.getDefinitionId())
                .in(BizFlowNode::getNodeType, FlowNodeType.APPROVAL.getCode(), FlowNodeType.START.getCode())
                .lt(BizFlowNode::getNodeSort, currentNode.getNodeSort())
                .orderByAsc(BizFlowNode::getNodeSort));
        // 「由上一审批人指定」的节点只有在变量里已有选择结果时才能作为驳回目标，
        // 否则驳回去解析不出审批人、待办建不出来，流程卡死
        BizFlowInstance instance = instanceMapper.selectById(task.getInstanceId());
        Map<String, Object> flowVars = instance == null ? Collections.emptyMap() : loadFlowVariables(instance);
        return nodes.stream()
            .filter(n -> !isPick(n) || flowVars.get(pickVarKey(n.getNodeId())) != null)
            .map(n -> MapstructUtils.convert(n, BizFlowNodeVo.class))
            .toList();
    }

    /**
     * 查询当前任务通过后、下一个审批节点的待指定审批人候选池
     *
     * <p>候选池口径与引擎解析一致：node 上的 user / role / expr 配置，按当前流程变量求值。
     * 弹窗里选完到提交之间池子可能变化（角色成员增删、表达式结果变化），
     * 提交时 {@code approve} 会按同一口径重新校验，越界的选择会被整单拒绝。</p>
     */
    @Override
    public NextApproverVo nextApprovers(Long taskId) {
        BizFlowTask task = checkPendingTask(taskId, LoginHelper.getUserId());
        BizFlowInstance instance = instanceMapper.selectById(task.getInstanceId());
        if (instance == null) {
            throw new ServiceException("流程实例不存在");
        }
        BizFlowNode currentNode = nodeMapper.selectById(task.getNodeId());
        // 会签节点只有最后一名审批人点通过时才会推进，其余人不必（也不该）指定下一节点审批人
        if (currentNode != null && ApproveMode.ALL.getCode().equals(currentNode.getApproveMode())
            && taskMapper.selectCount(Wrappers.<BizFlowTask>lambdaQuery()
                .eq(BizFlowTask::getInstanceId, task.getInstanceId())
                .eq(BizFlowTask::getNodeId, task.getNodeId())
                .eq(BizFlowTask::getStatus, TaskStatus.PENDING.getCode())) > 1) {
            return null;
        }
        long currentSort = currentNode != null ? currentNode.getNodeSort() : Long.MIN_VALUE;
        Map<String, Object> evalVars = buildEvalVariables(instance, loadFlowVariables(instance));
        BizFlowNode nextNode = findNextActivatedNode(loadNodes(instance.getDefinitionId()), currentSort, evalVars);
        if (nextNode == null || !isPick(nextNode)) {
            return null;
        }
        List<Long> pool = resolveApproverPool(nextNode, evalVars).stream().distinct().toList();
        Map<Long, String> nickNames = pool.isEmpty()
            ? Collections.emptyMap() : userService.selectUserNicksByIds(pool);
        NextApproverVo vo = new NextApproverVo();
        vo.setNodeId(nextNode.getNodeId());
        vo.setNodeName(nextNode.getNodeName());
        vo.setApproveMode(nextNode.getApproveMode());
        vo.setCandidates(pool.stream().map(id -> {
            NextApproverVo.Candidate candidate = new NextApproverVo.Candidate();
            candidate.setUserId(id);
            candidate.setNickName(nickNames.get(id));
            return candidate;
        }).toList());
        return vo;
    }

    /**
     * 校验当前登录人是否有权查看该流程实例
     *
     * <p>可见口径：流程发起人、链路参与人（拿过任务或操作过历史）、持有
     * {@code flow:flowInstance:query} 的流程管理员。非请求线程（无登录态）不限制。</p>
     *
     * @param instanceId 流程实例ID
     */
    @Override
    public void checkInstanceReadable(Long instanceId) {
        BizFlowInstance instance = instanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new ServiceException("流程实例不存在");
        }
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            return;
        }
        if (userId.equals(instance.getInitiatorId())
            || StpUtil.hasPermission(INSTANCE_VIEW_PERMISSION)
            || StpUtil.hasPermission(INSTANCE_LIST_PERMISSION)) {
            return;
        }
        // 链路参与人：当前任务处理人/候选人，或历史操作人（换人重走后历史不清洗，仍可查看）
        // candidate_ids 是逗号分隔字符串，交给 DataBaseHelper 按当前数据库方言生成匹配条件：
        // MySQL 走 find_in_set，PostgreSQL 走 strpos，避免硬编码 MySQL 专用函数导致 PG 报错
        Long taskCount = taskMapper.selectCount(
            Wrappers.<BizFlowTask>lambdaQuery()
                .eq(BizFlowTask::getInstanceId, instanceId)
                .and(w -> w.eq(BizFlowTask::getAssigneeId, userId)
                    .or().apply(DataBaseHelper.findInSet(userId, "candidate_ids"))));
        if (taskCount != null && taskCount > 0) {
            return;
        }
        Long historyCount = historyMapper.selectCount(
            Wrappers.<BizFlowHistory>lambdaQuery()
                .eq(BizFlowHistory::getInstanceId, instanceId)
                .eq(BizFlowHistory::getOperatorId, userId));
        if (historyCount != null && historyCount > 0) {
            return;
        }
        throw new ServiceException("无权查看该流程");
    }

    /**
     * 根据流程实例ID获取审批链路（按任务执行顺序，含驳回回溯）
     *
     * <p>「由上一审批人指定审批人」（pickAssignee = 1）的下游节点在指定之前不建任务行，
     * 只查 biz_flow_task 会让它从链路里消失；这里按实例当前变量补一条「未到达」占位，
     * 让链路展示出全部条件成立的后续节点。</p>
     */
    @Override
    public List<FlowTaskInfoVo> chain(Long instanceId) {
        // 审批链路含标题、业务ID、审批意见，必须做对象级鉴权（发起人 / 链路参与人 / 实例查看权限）
        checkInstanceReadable(instanceId);
        List<BizFlowTask> tasks = taskMapper.selectList(
            Wrappers.<BizFlowTask>lambdaQuery()
                .eq(BizFlowTask::getInstanceId, instanceId)
                // 按节点顺序 + 任务创建顺序展示：驳回回溯后新任务的 taskId 更大，只按 taskId 排序会错位
                .orderByAsc(BizFlowTask::getNodeSort)
                .orderByAsc(BizFlowTask::getTaskId));
        List<FlowTaskInfoVo> vos = new ArrayList<>(toTaskInfoVos(tasks));
        BizFlowInstance instance = instanceMapper.selectById(instanceId);
        // 只有进行中的流程才有「还没到达的节点」；结束态的链路就是已生成的任务
        if (instance == null || !FlowInstanceStatus.RUNNING.getCode().equals(instance.getStatus())) {
            return vos;
        }
        long lastSort = tasks.stream().map(BizFlowTask::getNodeSort).filter(Objects::nonNull)
            .mapToLong(Long::longValue).max().orElse(Long.MIN_VALUE);
        Set<Long> existingNodeIds = tasks.stream().map(BizFlowTask::getNodeId).collect(Collectors.toSet());
        Map<String, Object> evalVars = buildEvalVariables(instance, loadFlowVariables(instance));
        for (BizFlowNode node : loadNodes(instance.getDefinitionId())) {
            if (node.getNodeSort() == null || node.getNodeSort() <= lastSort
                || existingNodeIds.contains(node.getNodeId())
                || !FlowNodeType.APPROVAL.getCode().equals(node.getNodeType())
                // 条件不成立的节点本来就不会被生成任务，链路里也不该出现
                || !evaluateCondition(node.getConditionExpr(), evalVars)) {
                continue;
            }
            FlowTaskInfoVo vo = new FlowTaskInfoVo();
            vo.setInstanceId(instanceId);
            vo.setNodeId(node.getNodeId());
            vo.setNodeSort(node.getNodeSort());
            vo.setNodeName(node.getNodeName());
            vo.setApproveMode(node.getApproveMode());
            vo.setStatus(TaskStatus.NOT_REACHED.getCode());
            vo.setTitle(instance.getTitle());
            vo.setInitiatorId(instance.getInitiatorId());
            vo.setBusinessType(instance.getBusinessType());
            vo.setBusinessId(instance.getBusinessId());
            vos.add(vo);
        }
        return vos;
    }

    /**
     * 组装任务信息（补充节点名与实例信息）
     */
    private List<FlowTaskInfoVo> toTaskInfoVos(List<BizFlowTask> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> nodeIds = tasks.stream().map(BizFlowTask::getNodeId).collect(Collectors.toSet());
        Set<Long> instanceIds = tasks.stream().map(BizFlowTask::getInstanceId).collect(Collectors.toSet());
        Map<Long, BizFlowNode> nodeMap = nodeMapper.selectList(Wrappers.<BizFlowNode>lambdaQuery().in(BizFlowNode::getNodeId, nodeIds))
            .stream().collect(Collectors.toMap(BizFlowNode::getNodeId, n -> n));
        Map<Long, BizFlowInstance> instanceMap = instanceMapper.selectList(Wrappers.<BizFlowInstance>lambdaQuery().in(BizFlowInstance::getInstanceId, instanceIds))
            .stream().collect(Collectors.toMap(BizFlowInstance::getInstanceId, i -> i));
        // 处理人/发起人昵称由 VO 上的 @Translation 在序列化时填充
        return tasks.stream().map(task -> {
            FlowTaskInfoVo vo = new FlowTaskInfoVo();
            vo.setTaskId(task.getTaskId());
            vo.setInstanceId(task.getInstanceId());
            vo.setNodeId(task.getNodeId());
            vo.setNodeSort(task.getNodeSort());
            vo.setAssigneeId(task.getAssigneeId());
            vo.setStatus(task.getStatus());
            vo.setCommentContent(task.getCommentContent());
            vo.setAssignTime(task.getAssignTime());
            vo.setHandleTime(task.getHandleTime());
            BizFlowNode node = nodeMap.get(task.getNodeId());
            if (node != null) {
                vo.setNodeName(node.getNodeName());
                // 链路图据此标注 单人 / 会签 / 或签
                vo.setApproveMode(node.getApproveMode());
            }
            BizFlowInstance instance = instanceMap.get(task.getInstanceId());
            if (instance != null) {
                vo.setTitle(instance.getTitle());
                vo.setInitiatorId(instance.getInitiatorId());
                vo.setBusinessType(instance.getBusinessType());
                vo.setBusinessId(instance.getBusinessId());
            }
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * 校验实例仍处于进行中：终态实例（已通过/已驳回/已撤销）不允许再被任务动作推进
     *
     * <p>没有这层校验时，驳回/撤销后残留的待办仍能把流程重新推起来，
     * 出现「已撤销实例又长出待办」「已通过实例又被改写」。</p>
     *
     * @param instance 流程实例
     */
    private void assertInstanceRunning(BizFlowInstance instance) {
        if (!FlowInstanceStatus.RUNNING.getCode().equals(instance.getStatus())) {
            throw new ServiceException("流程当前状态不允许该操作，请刷新后重试");
        }
    }

    /**
     * 校验待办任务是否存在且当前用户可处理
     */
    private BizFlowTask checkPendingTask(Long taskId, Long userId) {
        BizFlowTask task = taskMapper.selectById(taskId);
        if (task == null || !TaskStatus.PENDING.getCode().equals(task.getStatus())) {
            throw new ServiceException("任务不存在或已处理");
        }
        if (!isAssignee(task, userId)) {
            throw new ServiceException("无权处理该任务");
        }
        return task;
    }

    /**
     * 判断当前用户是否为任务处理人（处理人本人或或签候选人）
     */
    private boolean isAssignee(BizFlowTask task, Long userId) {
        if (task.getAssigneeId() != null && task.getAssigneeId().equals(userId)) {
            return true;
        }
        return StringUtils.isNotBlank(task.getCandidateIds())
            && Arrays.asList(task.getCandidateIds().split(",")).contains(String.valueOf(userId));
    }

    /**
     * 按条件生成下游链路：第一个满足条件的审批节点生成待办，其余生成未到达
     *
     * @return 是否激活了新的待办节点
     */
    private boolean generateChain(BizFlowInstance instance, List<BizFlowNode> nodes, long afterSort, Map<String, Object> evalVars) {
        boolean activated = false;
        for (BizFlowNode node : nodes) {
            if (node.getNodeSort() == null || node.getNodeSort() <= afterSort) {
                continue;
            }
            // 仅处理审批节点（跳过开始/结束）
            if (!FlowNodeType.APPROVAL.getCode().equals(node.getNodeType())) {
                continue;
            }
            // 条件不满足则跳过（不生成任务）
            if (!evaluateCondition(node.getConditionExpr(), evalVars)) {
                continue;
            }
            List<Long> approvers = resolveApprovers(node, evalVars);
            if (!activated) {
                if (approvers.isEmpty()) {
                    throw new ServiceException(isPick(node)
                        ? "节点[" + node.getNodeName() + "]的审批人需由上一审批人指定"
                        : "节点[" + node.getNodeName() + "]未配置审批人");
                }
                createTasks(instance, node, approvers, TaskStatus.PENDING);
                activated = true;
            } else {
                createTasks(instance, node, approvers, TaskStatus.NOT_REACHED);
            }
        }
        return activated;
    }

    /**
     * 删除指定排序之后的下游任务（物理删除）
     */
    private void clearDownstream(BizFlowInstance instance, long afterSort) {
        taskMapper.physicalDeleteDownstream(instance.getInstanceId(), afterSort);
    }

    /**
     * 生成节点任务（单人/会签/或签均为每人一条）
     *
     * <p>审批人先去重：{@code resolveApprovers} 的 ROLE 分支（一人多角色）与 EXPR 分支
     * （部门负责人缺失时回退部门全员）都可能返回重复 userId，不去重会让同一个人拿到多条待办、
     * 并收到多条站内信。</p>
     *
     * <p>仅「已激活（PENDING）」的待办会发布 {@link FlowTaskCreatedEvent} 通知审批人；
     * NOT_REACHED 是链路预生成、还没轮到人办，不通知。</p>
     */
    private void createTasks(BizFlowInstance instance, BizFlowNode node, List<Long> approvers, TaskStatus status) {
        if (approvers == null || approvers.isEmpty()) {
            return;
        }
        List<Long> distinctApprovers = approvers.stream().distinct().toList();
        // 只有「或签」需要候选人池（任意候选人可处理任一任务行）；
        // 单人/会签只认自己的 assigneeId，否则同一节点的人可以互相代签、把会签一个人点完
        String candidateIds = ApproveMode.ANY.getCode().equals(node.getApproveMode())
            ? distinctApprovers.stream().map(String::valueOf).collect(Collectors.joining(","))
            : "";
        List<BizFlowTask> created = new ArrayList<>();
        for (Long approver : distinctApprovers) {
            BizFlowTask task = new BizFlowTask();
            task.setInstanceId(instance.getInstanceId());
            task.setNodeId(node.getNodeId());
            task.setNodeSort(node.getNodeSort());
            task.setAssigneeId(approver);
            task.setCandidateIds(candidateIds);
            task.setStatus(status.getCode());
            if (TaskStatus.PENDING == status) {
                task.setAssignTime(new Date());
            }
            taskMapper.insert(task);
            created.add(task);
        }
        // 通知由监听器在事务提交后异步发出（见 FlowNotifyListener），此处只负责发事件
        if (TaskStatus.PENDING == status) {
            publishTaskCreated(instance, node, created, LoginHelper.getUserId());
        }
    }

    /**
     * 发布「待办已创建」事件（通知的唯一出口，避免埋点散落）
     *
     * @param instance   流程实例
     * @param node       刚激活的节点
     * @param tasks      本次新创建的待办任务
     * @param operatorId 触发人ID（发起人 / 审批人 / 转办人）
     */
    private void publishTaskCreated(BizFlowInstance instance, BizFlowNode node,
                                    List<BizFlowTask> tasks, Long operatorId) {
        applicationEventPublisher.publishEvent(new FlowTaskCreatedEvent(instance, node, tasks, operatorId));
    }

    /**
     * 单人/或签：一人处理完后，同节点其余待办 → 已跳过
     *
     * <p>单人节点若按角色解析出多名审批人（处理人是「先到先得」），必须在这里清掉其余待办，
     * 否则残留的 PENDING 会让人重复推进下游；会签（ALL）要等所有人，不能清理。</p>
     */
    private void handleNonAllSiblings(BizFlowTask handledTask, String approveMode) {
        if (ApproveMode.ALL.getCode().equals(approveMode)) {
            return;
        }
        List<BizFlowTask> siblings = taskMapper.selectList(
            Wrappers.<BizFlowTask>lambdaQuery()
                .eq(BizFlowTask::getInstanceId, handledTask.getInstanceId())
                .eq(BizFlowTask::getNodeId, handledTask.getNodeId())
                .eq(BizFlowTask::getStatus, TaskStatus.PENDING.getCode()));
        for (BizFlowTask sibling : siblings) {
            sibling.setStatus(TaskStatus.SKIPPED.getCode());
            sibling.setHandleTime(new Date());
            taskMapper.updateById(sibling);
        }
    }

    /**
     * 驳回时处理同节点其余待办任务（会签→已撤销，单人/或签→已跳过），保证同一节点只有一次驳回
     */
    private void handleRejectSiblings(BizFlowTask rejectedTask, String approveMode) {
        // 会签其余待办 → 已撤销；单人/或签其余待办 → 已跳过
        TaskStatus siblingStatus = ApproveMode.ALL.getCode().equals(approveMode)
            ? TaskStatus.CANCELED : TaskStatus.SKIPPED;
        List<BizFlowTask> siblings = taskMapper.selectList(
            Wrappers.<BizFlowTask>lambdaQuery()
                .eq(BizFlowTask::getInstanceId, rejectedTask.getInstanceId())
                .eq(BizFlowTask::getNodeId, rejectedTask.getNodeId())
                .eq(BizFlowTask::getStatus, TaskStatus.PENDING.getCode()));
        for (BizFlowTask sibling : siblings) {
            sibling.setStatus(siblingStatus.getCode());
            sibling.setHandleTime(new Date());
            taskMapper.updateById(sibling);
        }
    }

    /**
     * 判断节点是否完成（会签需全部通过，单人/或签一人即完成）
     */
    private boolean isNodeCompleted(Long instanceId, Long nodeId, String approveMode) {
        if (!ApproveMode.ALL.getCode().equals(approveMode)) {
            return true;
        }
        Long pending = taskMapper.selectCount(
            Wrappers.<BizFlowTask>lambdaQuery()
                .eq(BizFlowTask::getInstanceId, instanceId)
                .eq(BizFlowTask::getNodeId, nodeId)
                .eq(BizFlowTask::getStatus, TaskStatus.PENDING.getCode()));
        return pending == 0;
    }

    /**
     * 解析节点审批人
     *
     * <p>pickAssignee = 1 的节点只认上一审批人写入的选择结果（流程变量），
     * 其余节点直接按自身配置解析。</p>
     */
    private List<Long> resolveApprovers(BizFlowNode node, Map<String, Object> evalVars) {
        if (isPick(node)) {
            return filterActiveApprovers(toLongList(evalVars.get(pickVarKey(node.getNodeId()))));
        }
        return resolveApproverPool(node, evalVars);
    }

    /**
     * 解析节点配置的候选审批人（user 指定成员 / role 指定角色 / expr 表达式）
     *
     * <p>pickAssignee = 1 时这是「可选范围」而不是最终审批人。
     * 解析结果统一过一遍有效性过滤：停用/删除账号与散户账号不能成为审批人
     * （按角色解析直接读 sys_user_role，不过滤用户状态会产出永远处理不了的死待办）。</p>
     */
    private List<Long> resolveApproverPool(BizFlowNode node, Map<String, Object> evalVars) {
        String type = node.getApproverType();
        String config = node.getApproverConfig();
        if (StringUtils.isBlank(type) || StringUtils.isBlank(config)) {
            return Collections.emptyList();
        }
        if (ApproverType.USER.getCode().equals(type)) {
            return filterActiveApprovers(JSONUtil.parseArray(config).toList(Long.class));
        }
        if (ApproverType.ROLE.getCode().equals(type)) {
            List<Long> roleIds = JSONUtil.parseArray(config).toList(Long.class);
            return filterActiveApprovers(userService.selectUserIdsByRoleIds(roleIds));
        }
        if (ApproverType.EXPR.getCode().equals(type)) {
            return filterActiveApprovers(toLongList(evaluateSpel(config, evalVars)));
        }
        return Collections.emptyList();
    }

    /**
     * 过滤出可用的审批人：账号存在、状态正常（{@code selectListByIds} 已过滤）、且不是散户
     *
     * @param userIds 原始审批人ID列表（可能含 null/重复）
     * @return 去重后的有效审批人ID列表（可能为空，为空时由建链方明确报错）
     */
    private List<Long> filterActiveApprovers(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> distinct = userIds.stream().filter(Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, UserDTO> userMap = userService.selectListByIds(distinct).stream()
            .collect(Collectors.toMap(UserDTO::getUserId, user -> user, (a, b) -> a));
        return distinct.stream()
            .filter(id -> {
                UserDTO user = userMap.get(id);
                return user != null && !UserType.APP_USER.getUserType().equals(user.getUserType());
            })
            .toList();
    }

    /**
     * 节点是否配置为「由上一审批人指定审批人」
     *
     * @param node 流程节点
     * @return 是否由上一审批人指定
     */
    private boolean isPick(BizFlowNode node) {
        return "1".equals(node.getPickAssignee());
    }

    /**
     * 流程变量中「某节点指定审批人」的键
     *
     * @param nodeId 节点ID
     * @return 变量键
     */
    private String pickVarKey(Long nodeId) {
        return PICK_APPROVER_VAR_PREFIX + nodeId;
    }

    /**
     * 校验并记录「本级审批人指定下一节点审批人」的结果
     *
     * <p>只在下一个将要激活的节点是 pick 节点时生效：校验必选、单选节点只能选一人、
     * 且所选必须落在该节点配置的候选池内，然后写入流程变量供 {@code generateChain} 建待办时读取。
     * 与 approve 同一事务，校验不过整单回滚，不会留下「指定了但没建待办」的中间态。</p>
     *
     * @param nodes     流程定义下的全部节点（已按 nodeSort 排序）
     * @param afterSort 当前节点排序（只在其后找下一节点）
     * @param evalVars  当前求值变量（含本次提交的流程变量）
     * @param flowVars  待持久化的流程变量（选择结果写回这里）
     * @param bo        审批入参
     */
    private void resolvePickAssignee(List<BizFlowNode> nodes, long afterSort, Map<String, Object> evalVars,
                                     Map<String, Object> flowVars, BizFlowApproveBo bo) {
        BizFlowNode nextNode = findNextActivatedNode(nodes, afterSort, evalVars);
        if (nextNode == null || !isPick(nextNode)) {
            return;
        }
        List<Long> picked = bo.getNextApproverIds() == null ? Collections.emptyList()
            : bo.getNextApproverIds().stream().filter(Objects::nonNull).distinct().toList();
        if (picked.isEmpty()) {
            throw new ServiceException("请指定节点[" + nextNode.getNodeName() + "]的审批人");
        }
        if (ApproveMode.SINGLE.getCode().equals(nextNode.getApproveMode()) && picked.size() > 1) {
            throw new ServiceException("节点[" + nextNode.getNodeName() + "]为单人审批，只能指定一名审批人");
        }
        List<Long> pool = resolveApproverPool(nextNode, evalVars);
        if (pool.isEmpty()) {
            throw new ServiceException("节点[" + nextNode.getNodeName() + "]的候选审批人为空，请检查其审批人配置");
        }
        if (!pool.containsAll(picked)) {
            throw new ServiceException("所选审批人不在节点[" + nextNode.getNodeName() + "]的候选范围内，请刷新后重新选择");
        }
        // 同一节点后重新审批时覆盖上一轮的选择
        flowVars.put(pickVarKey(nextNode.getNodeId()), picked);
    }

    /**
     * 找出排序之后、条件满足时第一个会被激活的审批节点
     *
     * <p>判据与 {@link #generateChain} 一致（审批节点 + 条件表达式为真），
     * 弹窗预览与提交校验共用，避免两边算出不同的「下一节点」。</p>
     */
    private BizFlowNode findNextActivatedNode(List<BizFlowNode> nodes, long afterSort, Map<String, Object> evalVars) {
        for (BizFlowNode node : nodes) {
            if (node.getNodeSort() == null || node.getNodeSort() <= afterSort) {
                continue;
            }
            if (!FlowNodeType.APPROVAL.getCode().equals(node.getNodeType())) {
                continue;
            }
            if (!evaluateCondition(node.getConditionExpr(), evalVars)) {
                continue;
            }
            return node;
        }
        return null;
    }

    /**
     * 剥掉客户端传入的引擎保留变量（当前只有「指定审批人」前缀）
     *
     * <p>选择结果只能由 {@code resolvePickAssignee} 校验后写入，客户端带了同名前缀的键
     * 一律丢弃 —— 否则发起时伪造一个键就能让 pick 节点直接拿到审批人。</p>
     */
    private Map<String, Object> sanitizeVariables(Map<String, Object> vars) {
        Map<String, Object> result = new HashMap<>();
        if (vars == null) {
            return result;
        }
        vars.forEach((key, value) -> {
            if (key != null && !key.startsWith(PICK_APPROVER_VAR_PREFIX)) {
                result.put(key, value);
            }
        });
        return result;
    }

    /**
     * 求值条件表达式，为空表示总是参与
     */
    private boolean evaluateCondition(String conditionExpr, Map<String, Object> evalVars) {
        if (StringUtils.isBlank(conditionExpr)) {
            return true;
        }
        Object result = evaluateSpel(conditionExpr, evalVars);
        if (result instanceof Boolean bool) {
            return bool;
        }
        if (result == null) {
            return false;
        }
        return Convert.toBool(result, false);
    }

    /**
     * 求值 SpEL 表达式（支持 ${} 包裹、变量、#类名.方法名(参数) Bean 调用）
     *
     * <p>表达式来自管理端配置，写错/Bean 不存在时统一转成业务异常并带上表达式原文，
     * 避免每次审批都抛 500 且日志里看不出是哪个节点配错。</p>
     */
    private Object evaluateSpel(String expression, Map<String, Object> evalVars) {
        if (StringUtils.isBlank(expression)) {
            return null;
        }
        String expr = expression.trim();
        try {
            // 支持 ${...} 包裹写法
            if (expr.startsWith("${") && expr.endsWith("}")) {
                expr = expr.substring(2, expr.length() - 1);
            }
            // 将 #类名 转为 Spring SpEL 的 @beanName 引用
            expr = expr.replaceAll("#([A-Z][a-zA-Z0-9_]*)", "@$1");
            StandardEvaluationContext context = new StandardEvaluationContext();
            if (evalVars != null) {
                evalVars.forEach(context::setVariable);
            }
            context.setBeanResolver((ctx, beanName) -> resolveBean(beanName));
            return SPEL_PARSER.parseExpression(expr).getValue(context);
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("流程表达式求值失败：expression={}", expression, e);
            throw new ServiceException("流程表达式配置错误：" + expression);
        }
    }

    /**
     * 解析 Spring Bean（支持精确名、首字母小写名、按类名/接口名匹配）
     */
    private Object resolveBean(String beanName) throws AccessException {
        if (applicationContext.containsBean(beanName)) {
            return applicationContext.getBean(beanName);
        }
        String decapitalized = Character.toLowerCase(beanName.charAt(0)) + beanName.substring(1);
        if (applicationContext.containsBean(decapitalized)) {
            return applicationContext.getBean(decapitalized);
        }
        for (String name : applicationContext.getBeanDefinitionNames()) {
            Class<?> type = applicationContext.getType(name);
            if (type != null && (type.getSimpleName().equals(beanName) || type.getSimpleName().equals("I" + beanName))) {
                return applicationContext.getBean(name);
            }
        }
        throw new AccessException("无法解析Bean: " + beanName);
    }

    /**
     * 将 SpEL 结果转换为用户ID列表
     */
    private List<Long> toLongList(Object result) {
        if (result == null) {
            return Collections.emptyList();
        }
        if (result instanceof Collection<?> coll) {
            // 表达式可能返回含 null 的集合，直接 Convert 会得到 null 元素，进而建出 assignee 为空的任务
            return coll.stream().map(Convert::toLong).filter(Objects::nonNull).collect(Collectors.toList());
        }
        if (result instanceof Number num) {
            return List.of(num.longValue());
        }
        Long value = Convert.toLong(result);
        return value == null ? Collections.emptyList() : List.of(value);
    }

    /**
     * 加载定义下的所有节点（按 nodeSort 排序）
     */
    private List<BizFlowNode> loadNodes(Long definitionId) {
        return nodeMapper.selectList(
            Wrappers.<BizFlowNode>lambdaQuery()
                .eq(BizFlowNode::getDefinitionId, definitionId)
                .orderByAsc(BizFlowNode::getNodeSort));
    }

    /**
     * 加载实例持久化的流程变量
     */
    private Map<String, Object> loadFlowVariables(BizFlowInstance instance) {
        if (StringUtils.isBlank(instance.getVariables())) {
            return new HashMap<>();
        }
        return new HashMap<>(JSONUtil.parseObj(instance.getVariables()));
    }

    /**
     * 构建求值变量：流程变量 + 内置变量（发起人/当前用户）
     */
    private Map<String, Object> buildEvalVariables(BizFlowInstance instance, Map<String, Object> flowVars) {
        Map<String, Object> vars = new HashMap<>(flowVars);
        vars.put("initiatorId", instance.getInitiatorId());
        vars.put("userId", LoginHelper.getUserId());
        return vars;
    }

    /**
     * 更新实例的当前节点ID集合（待办任务所在节点）
     */
    private void updateCurrentNodeIds(BizFlowInstance instance) {
        List<BizFlowTask> pending = taskMapper.selectList(
            Wrappers.<BizFlowTask>lambdaQuery()
                .eq(BizFlowTask::getInstanceId, instance.getInstanceId())
                .eq(BizFlowTask::getStatus, TaskStatus.PENDING.getCode()));
        Set<Long> nodeIds = pending.stream().map(BizFlowTask::getNodeId).collect(Collectors.toSet());
        instance.setCurrentNodeIds(nodeIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
    }

    /**
     * 保存审批拓展数据（审批/驳回/转办时随请求传入的图片、附件等）
     *
     * @param taskId   关联的审批任务ID
     * @param taskExts 拓展数据列表
     */
    private void saveTaskExts(Long taskId, List<BizFlowTaskExtBo> taskExts) {
        if (taskExts == null || taskExts.isEmpty()) {
            return;
        }
        for (BizFlowTaskExtBo extBo : taskExts) {
            if (extBo == null) {
                continue;
            }
            // 级联校验在默认分组下不生效（BO 上的约束是 AddGroup/EditGroup），这里显式兜住
            if (StringUtils.isBlank(extBo.getFieldName())) {
                throw new ServiceException("审批拓展字段名不能为空");
            }
            BizFlowTaskExt ext = MapstructUtils.convert(extBo, BizFlowTaskExt.class);
            // 由服务端强制指定关联任务ID，忽略前端传入的 taskId / extId
            ext.setExtId(null);
            ext.setTaskId(taskId);
            extMapper.insert(ext);
        }
    }

    /**
     * 记录流程历史
     */
    private void saveHistory(BizFlowInstance instance, BizFlowTask task, BizFlowNode node, HistoryAction action,
                             Long operatorId, String comment) {
        saveHistory(instance, task, node, action, operatorId, comment, null, null);
    }

    /**
     * 记录流程历史（含来源/目标节点）
     */
    private void saveHistory(BizFlowInstance instance, BizFlowTask task, BizFlowNode node, HistoryAction action,
                             Long operatorId, String comment, Long fromNodeId, Long toNodeId) {
        BizFlowHistory history = new BizFlowHistory();
        history.setInstanceId(instance.getInstanceId());
        if (task != null) {
            history.setTaskId(task.getTaskId());
        }
        if (node != null) {
            history.setNodeId(node.getNodeId());
            history.setNodeName(node.getNodeName());
        }
        history.setOperatorId(operatorId);
        history.setAction(action.getCode());
        history.setFromNodeId(fromNodeId);
        history.setToNodeId(toNodeId);
        history.setCommentContent(comment);
        historyMapper.insert(history);
    }

    /**
     * 取当前登录用户ID，非请求线程（定时任务）无登录态时兜底为超管
     *
     * @return 用户ID
     */
    private Long currentUserIdOrDefault() {
        Long userId = LoginHelper.getUserId();
        return userId == null ? SystemConstants.SUPER_ADMIN_ID : userId;
    }

    /**
     * 调用业务放行校验器：不通过直接抛异常，同意动作整体回滚
     *
     * @param instance 流程实例
     * @param task     当前任务
     * @param node     当前节点
     * @param bo       本次同意入参
     */
    private void validateBeforeApprove(BizFlowInstance instance, BizFlowTask task, BizFlowNode node, BizFlowApproveBo bo) {
        for (FlowApproveValidator validator : approveValidators) {
            if (validator.supports(instance.getBusinessType())) {
                validator.validate(instance, task, node, bo);
            }
        }
    }

    /**
     * 转办目标校验：不能转给自己，且目标必须是存在、启用、可登录的账号
     *
     * <p>引擎本身不限制接收人范围（不校验节点候选池），这里只兜住两类会直接坏事的转办：
     * 转给自己（留下无意义的 TRANSFERRED 历史）、转给停用 / 已删除 / 散户账号
     * （停用账号登不进来，待办直接变成死单；app_user 不许访问管理端接口，同样处理不了）。
     * 转给流程发起人是允许的：发起人若正好是本节点的审批人，转回去就是「退回原办人」的正常诉求。
     * 候选池校验留给「按节点解析审批人」那一层，不在此处做（pick_assignee 节点要读流程变量）。</p>
     *
     * @param operatorId    当前登录用户（原任务处理人）
     * @param newAssigneeId 转办目标用户ID
     */
    private void validateTransferTarget(Long operatorId, Long newAssigneeId) {
        if (Objects.equals(operatorId, newAssigneeId)) {
            throw new ServiceException("不能转办给自己");
        }
        // selectListByIds 自带 status = 正常 与 del_flag = 未删除，查不到即「不存在 / 已停用 / 已删除」
        UserDTO target = userService.selectListByIds(List.of(newAssigneeId)).stream().findFirst().orElse(null);
        if (target == null) {
            throw new ServiceException("转办目标用户不存在或已停用");
        }
        if (UserType.APP_USER.getUserType().equals(target.getUserType())) {
            throw new ServiceException("散户账号不能接收转办任务");
        }
    }

}
