package cn.axdxa.biz.flow.service.impl;

import cn.axdxa.biz.flow.domain.BizFlowItemDecision;
import cn.axdxa.biz.flow.domain.BizFlowNode;
import cn.axdxa.biz.flow.domain.BizFlowTask;
import cn.axdxa.biz.flow.domain.vo.BizFlowItemDecisionVo;
import cn.axdxa.biz.flow.enums.TaskStatus;
import cn.axdxa.biz.flow.mapper.BizFlowItemDecisionMapper;
import cn.axdxa.biz.flow.mapper.BizFlowNodeMapper;
import cn.axdxa.biz.flow.mapper.BizFlowTaskMapper;
import cn.axdxa.biz.flow.service.IBizFlowItemDecisionService;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.StringUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/**
 * 流程条目判定 Service 实现
 *
 * @author axdxa
 * @date 2026-10-21
 */
@RequiredArgsConstructor
@Service
public class BizFlowItemDecisionServiceImpl implements IBizFlowItemDecisionService {

    /**
     * 同意标记（字典 sys_yes_no 的 Y）
     */
    private static final String AGREE_FLAG_YES = "Y";

    /**
     * 驳回标记（字典 sys_yes_no 的 N）
     */
    private static final String AGREE_FLAG_NO = "N";

    private final BizFlowItemDecisionMapper baseMapper;
    private final BizFlowTaskMapper taskMapper;
    private final BizFlowNodeMapper nodeMapper;

    /**
     * 记录一条判定
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void decide(BizFlowTask task, Long itemId, String agreeFlag, String auditRemark) {
        if (task == null || task.getTaskId() == null) {
            throw new ServiceException("流程任务不存在");
        }
        if (itemId == null) {
            throw new ServiceException("业务条目ID不能为空");
        }
        if (!AGREE_FLAG_YES.equals(agreeFlag) && !AGREE_FLAG_NO.equals(agreeFlag)) {
            throw new ServiceException("审批结果只能是同意或驳回");
        }
        if (!TaskStatus.PENDING.getCode().equals(task.getStatus())) {
            throw new ServiceException("任务已处理，不能继续审批");
        }
        // 同一任务对同一条目只允许一次判定（并发重复提交由 uk_task_item 兜底）
        boolean exists = baseMapper.exists(Wrappers.<BizFlowItemDecision>lambdaQuery()
            .eq(BizFlowItemDecision::getTaskId, task.getTaskId())
            .eq(BizFlowItemDecision::getItemId, itemId));
        if (exists) {
            throw new ServiceException("该条目在当前节点已审批");
        }
        BizFlowItemDecision add = new BizFlowItemDecision();
        add.setTaskId(task.getTaskId());
        add.setItemId(itemId);
        add.setNodeId(task.getNodeId());
        add.setNodeSort(task.getNodeSort());
        // 节点名称做快照：重新提交会逻辑删除上一轮任务，节点改过名后仍要能看清是哪个节点判的
        BizFlowNode node = task.getNodeId() == null ? null : nodeMapper.selectById(task.getNodeId());
        add.setNodeName(node == null ? "" : node.getNodeName());
        add.setAgreeFlag(agreeFlag);
        add.setAuditRemark(StringUtils.trimToNull(auditRemark));
        baseMapper.insert(add);
    }

    /**
     * 查询当前一轮中指定条目的全部判定
     */
    @Override
    public List<BizFlowItemDecisionVo> listCurrentRound(Long instanceId, Collection<Long> itemIds) {
        if (instanceId == null || itemIds == null || itemIds.isEmpty()) {
            return List.of();
        }
        // 当前一轮 = 实例下未被逻辑删除的任务（del_flag 由 @TableLogic 自动追加），且只认「真正承载过节点」的任务：
        // 或签其余候选人（已跳过）、会签被驳回时其余待办（已撤销）、转办前的任务、未到达的任务上残留的判定
        // 都不算数 —— 否则或签里两个候选人各判一遍，落败一方的驳回会把整批带成「已驳回」
        List<Long> taskIds = taskMapper.selectList(Wrappers.<BizFlowTask>lambdaQuery()
                .select(BizFlowTask::getTaskId)
                .eq(BizFlowTask::getInstanceId, instanceId)
                .in(BizFlowTask::getStatus, TaskStatus.PENDING.getCode(), TaskStatus.APPROVED.getCode(),
                    TaskStatus.REJECTED.getCode()))
            .stream().map(BizFlowTask::getTaskId).toList();
        if (taskIds.isEmpty()) {
            return List.of();
        }
        return baseMapper.selectVoList(Wrappers.<BizFlowItemDecision>lambdaQuery()
            .in(BizFlowItemDecision::getTaskId, taskIds)
            .in(BizFlowItemDecision::getItemId, itemIds)
            .orderByAsc(BizFlowItemDecision::getNodeSort)
            .orderByAsc(BizFlowItemDecision::getDecisionId));
    }

}
