package cn.axdxa.biz.flow.service;

import cn.axdxa.biz.flow.domain.BizFlowTask;
import cn.axdxa.biz.flow.domain.bo.BizFlowApproveBo;
import cn.axdxa.biz.flow.domain.bo.BizFlowRejectBo;
import cn.axdxa.biz.flow.domain.bo.BizFlowResubmitBo;
import cn.axdxa.biz.flow.domain.bo.BizFlowStartBo;
import cn.axdxa.biz.flow.domain.bo.BizFlowTransferBo;
import cn.axdxa.biz.flow.domain.bo.FlowQueryBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowInstanceVo;
import cn.axdxa.biz.flow.domain.vo.BizFlowNodeVo;
import cn.axdxa.biz.flow.domain.vo.FlowTaskInfoVo;
import cn.axdxa.biz.flow.domain.vo.NextApproverVo;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;

import java.util.List;

/**
 * 审批流核心 Service（发起/同意/驳回/转办/查询，不区分 admin 与 client）
 *
 * @author axdxa
 */
public interface BizFlowService {

    /**
     * 发起流程：创建实例并按条件生成初始链路
     *
     * @param bo 发起入参
     * @return 流程实例ID
     */
    Long start(BizFlowStartBo bo);

    /**
     * 判断业务是否已存在流程实例
     *
     * <p>同一「业务类型 + 业务主键」恒等于一条流程实例；已驳回 / 已撤销由重新提交复用原实例。</p>
     *
     * @param businessType 业务类型
     * @param businessId   业务主键ID
     * @return 是否已存在流程实例
     */
    boolean existsByBusiness(String businessType, String businessId);

    /**
     * 同意审批：处理当前任务，并按条件重建下游链路
     *
     * @param bo 审批入参
     */
    void approve(BizFlowApproveBo bo);

    /**
     * 驳回：驳回至任意目标节点
     *
     * @param bo 驳回入参
     */
    void reject(BizFlowRejectBo bo);

    /**
     * 重新提交：已驳回 / 已撤销后，复用原实例重新生成链路
     *
     * <p>HTTP 调用仅允许当前发起人本人，或持有 {@code flow:flowInstance:edit} 的管理员（管理员代重走时
     * 发起人保持不变）；服务端内部显式指定 initiatorId 时不做此限制（业务自动重走 / 定时任务）。</p>
     *
     * @param bo 重新提交入参
     */
    void resubmit(BizFlowResubmitBo bo);

    /**
     * 重新审批：业务数据在流程通过后发生变更时，复用原实例重走一轮审批
     *
     * <p>与 {@link #resubmit} 的区别仅在允许重走的实例状态：本方法要求实例为「已通过」，
     * 重走后实例回到「进行中」，业务状态由 {@code FlowStatusListener} 回写为审批中。</p>
     *
     * <p>权限口径同 {@link #resubmit}：仅当前发起人或 {@code flow:flowInstance:edit} 管理员。</p>
     *
     * @param bo 重新审批入参（业务类型 + 业务主键 + 覆盖的标题与流程变量）
     */
    void reApprove(BizFlowResubmitBo bo);

    /**
     * 转办：将待办任务转交给他人
     *
     * @param bo 转办入参
     */
    void transfer(BizFlowTransferBo bo);

    /**
     * 我的待办分页列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 待办任务分页
     */
    TableDataInfo<FlowTaskInfoVo> todoPage(FlowQueryBo bo, PageQuery pageQuery);

    /**
     * 我的已办分页列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 已办任务分页
     */
    TableDataInfo<FlowTaskInfoVo> donePage(FlowQueryBo bo, PageQuery pageQuery);

    /**
     * 我的发起分页列表（当前用户发起的流程实例）
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 流程实例分页
     */
    TableDataInfo<BizFlowInstanceVo> initiatedPage(FlowQueryBo bo, PageQuery pageQuery);

    /**
     * 可驳回的目标节点列表（当前节点之前的审批节点）
     *
     * @param taskId 任务ID
     * @return 目标节点列表
     */
    List<BizFlowNodeVo> rejectTargets(Long taskId);

    /**
     * 查询当前任务通过后、下一个审批节点的待指定审批人候选池
     *
     * <p>仅当该节点配置了 pickAssignee = 1 时返回；否则返回 null（无需指定）。</p>
     *
     * @param taskId 当前待办任务ID（须为当前登录人的待办）
     * @return 候选池；下一节点无需指定时返回 null
     */
    NextApproverVo nextApprovers(Long taskId);

    /**
     * 根据流程实例ID获取审批链路（按节点排序）
     *
     * @param instanceId 流程实例ID
     * @return 链路任务列表
     */
    List<FlowTaskInfoVo> chain(Long instanceId);

    /**
     * 校验当前登录人是否有权查看该流程实例（发起人 / 链路参与人 / 流程实例查看权限）
     *
     * @param instanceId 流程实例ID
     */
    void checkInstanceReadable(Long instanceId);
    /**
     * 撤销流程：流程实例状态置为已撤销
     *
     * @param instanceId 流程实例ID
     */
    void cancel(Long instanceId);

    /**
     * 查询某用户在某业务上的当前待办任务
     *
     * <p>供业务侧在「逐条审批」前定位处理人自己的任务（判定记录挂在 task_id 上）。</p>
     *
     * @param businessType 业务类型
     * @param businessId   业务ID
     * @param userId       用户ID
     * @return 当前用户在该业务上的待办任务；没有实例、没有待办或不是处理人时返回 null
     */
    BizFlowTask queryPendingTask(String businessType, String businessId, Long userId);

    /**
     * 查询某业务的流程实例状态
     *
     * @param businessType 业务类型
     * @param businessId   业务ID
     * @return 流程实例状态编码（{@code FlowInstanceStatus#getCode()}）；无实例时返回 null
     */
    String queryInstanceStatus(String businessType, String businessId);

    /**
     * 查询某业务的流程实例ID
     *
     * <p>供业务侧按业务主键回查实例（如查某个条目的判定流水需要实例ID）。</p>
     *
     * @param businessType 业务类型
     * @param businessId   业务ID
     * @return 流程实例ID；无实例时返回 null
     */
    Long queryInstanceId(String businessType, String businessId);

}
