package cn.axdxa.biz.flow.service.impl;

import cn.axdxa.biz.flow.domain.BizFlowNode;
import cn.axdxa.biz.flow.domain.BizFlowTask;
import cn.axdxa.biz.flow.domain.bo.BizFlowTaskBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowTaskVo;
import cn.axdxa.biz.flow.mapper.BizFlowNodeMapper;
import cn.axdxa.biz.flow.mapper.BizFlowTaskMapper;
import cn.axdxa.biz.flow.service.IBizFlowTaskService;
import cn.axdxa.common.core.service.UserService;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 流程任务（实例节点，承载待办/已办/审批链路）Service业务层处理
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class BizFlowTaskServiceImpl implements IBizFlowTaskService {

    private final BizFlowTaskMapper baseMapper;
    private final BizFlowNodeMapper nodeMapper;
    private final UserService userService;

    /**
     * 分页查询流程任务（实例节点，承载待办/已办/审批链路）列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 流程任务（实例节点，承载待办/已办/审批链路）分页列表
     */
    @Override
    public TableDataInfo<BizFlowTaskVo> queryPageList(BizFlowTaskBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<BizFlowTask> lqw = buildQueryWrapper(bo);
        Page<BizFlowTaskVo> result = baseMapper.selectVoPage(pageQuery.build(), lqw);
        fillNodeNames(result.getRecords());
        return TableDataInfo.build(result);
    }

    /**
     * 批量反查节点名称
     */
    private void fillNodeNames(List<BizFlowTaskVo> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Set<Long> nodeIds = list.stream()
            .map(BizFlowTaskVo::getNodeId)
            .filter(nodeId -> nodeId != null)
            .collect(Collectors.toSet());
        if (nodeIds.isEmpty()) {
            return;
        }
        Map<Long, String> nodeNameMap = nodeMapper.selectList(
            Wrappers.<BizFlowNode>lambdaQuery().in(BizFlowNode::getNodeId, nodeIds)).stream()
            .collect(Collectors.toMap(BizFlowNode::getNodeId, BizFlowNode::getNodeName));
        list.forEach(vo -> vo.setNodeName(nodeNameMap.get(vo.getNodeId())));
    }

    private LambdaQueryWrapper<BizFlowTask> buildQueryWrapper(BizFlowTaskBo bo) {
        LambdaQueryWrapper<BizFlowTask> lqw = Wrappers.lambdaQuery();
        lqw.orderByAsc(BizFlowTask::getNodeSort).orderByAsc(BizFlowTask::getTaskId);
        lqw.eq(bo.getInstanceId() != null, BizFlowTask::getInstanceId, bo.getInstanceId());
        lqw.eq(bo.getNodeId() != null, BizFlowTask::getNodeId, bo.getNodeId());
        lqw.eq(bo.getNodeSort() != null, BizFlowTask::getNodeSort, bo.getNodeSort());
        lqw.eq(bo.getAssigneeId() != null, BizFlowTask::getAssigneeId, bo.getAssigneeId());
        // 处理人昵称模糊筛选：走通用 UserService，不在 biz 模块直接写 sys_user 子查询
        if (StringUtils.isNotBlank(bo.getAssigneeNickName())) {
            List<Long> assigneeIds = userService.selectUserIdsByNickNameLike(bo.getAssigneeNickName());
            lqw.in(BizFlowTask::getAssigneeId, assigneeIds.isEmpty() ? List.of(-1L) : assigneeIds);
        }
        lqw.eq(StringUtils.isNotBlank(bo.getCandidateIds()), BizFlowTask::getCandidateIds, bo.getCandidateIds());
        lqw.eq(bo.getOriginalAssigneeId() != null, BizFlowTask::getOriginalAssigneeId, bo.getOriginalAssigneeId());
        lqw.eq(bo.getParentTaskId() != null, BizFlowTask::getParentTaskId, bo.getParentTaskId());
        lqw.eq(StringUtils.isNotBlank(bo.getStatus()), BizFlowTask::getStatus, bo.getStatus());
        lqw.eq(StringUtils.isNotBlank(bo.getCommentContent()), BizFlowTask::getCommentContent, bo.getCommentContent());
        lqw.eq(bo.getAssignTime() != null, BizFlowTask::getAssignTime, bo.getAssignTime());
        lqw.eq(bo.getHandleTime() != null, BizFlowTask::getHandleTime, bo.getHandleTime());
        return lqw;
    }
}
