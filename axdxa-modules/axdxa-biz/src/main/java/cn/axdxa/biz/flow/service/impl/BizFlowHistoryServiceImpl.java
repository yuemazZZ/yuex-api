package cn.axdxa.biz.flow.service.impl;

import cn.axdxa.biz.flow.domain.BizFlowHistory;
import cn.axdxa.biz.flow.domain.BizFlowInstance;
import cn.axdxa.biz.flow.domain.bo.BizFlowHistoryBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowHistoryVo;
import cn.axdxa.biz.flow.mapper.BizFlowHistoryMapper;
import cn.axdxa.biz.flow.mapper.BizFlowInstanceMapper;
import cn.axdxa.biz.flow.service.IBizFlowHistoryService;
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
 * 流程历史Service业务层处理
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class BizFlowHistoryServiceImpl implements IBizFlowHistoryService {

    private final BizFlowHistoryMapper baseMapper;
    private final BizFlowInstanceMapper instanceMapper;
    private final UserService userService;

    /**
     * 分页查询流程历史列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 流程历史分页列表
     */
    @Override
    public TableDataInfo<BizFlowHistoryVo> queryPageList(BizFlowHistoryBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<BizFlowHistory> lqw = buildQueryWrapper(bo);
        Page<BizFlowHistoryVo> result = baseMapper.selectVoPage(pageQuery.build(), lqw);
        fillInstanceInfo(result.getRecords());
        return TableDataInfo.build(result);
    }

    /**
     * 批量补充流程标题/业务类型/业务ID（历史列表展示用）
     */
    private void fillInstanceInfo(List<BizFlowHistoryVo> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Set<Long> instanceIds = list.stream()
            .map(BizFlowHistoryVo::getInstanceId)
            .filter(id -> id != null)
            .collect(Collectors.toSet());
        if (instanceIds.isEmpty()) {
            return;
        }
        Map<Long, BizFlowInstance> instanceMap = instanceMapper.selectBatchIds(instanceIds).stream()
            .collect(Collectors.toMap(BizFlowInstance::getInstanceId, i -> i));
        list.forEach(vo -> {
            BizFlowInstance inst = instanceMap.get(vo.getInstanceId());
            if (inst != null) {
                vo.setTitle(inst.getTitle());
                vo.setBusinessType(inst.getBusinessType());
                vo.setBusinessId(inst.getBusinessId());
            }
        });
    }

    private LambdaQueryWrapper<BizFlowHistory> buildQueryWrapper(BizFlowHistoryBo bo) {
        LambdaQueryWrapper<BizFlowHistory> lqw = Wrappers.lambdaQuery();
        lqw.orderByAsc(BizFlowHistory::getHistoryId);
        lqw.eq(bo.getInstanceId() != null, BizFlowHistory::getInstanceId, bo.getInstanceId());
        lqw.eq(bo.getTaskId() != null, BizFlowHistory::getTaskId, bo.getTaskId());
        lqw.eq(bo.getNodeId() != null, BizFlowHistory::getNodeId, bo.getNodeId());
        lqw.like(StringUtils.isNotBlank(bo.getNodeName()), BizFlowHistory::getNodeName, bo.getNodeName());
        lqw.eq(bo.getOperatorId() != null, BizFlowHistory::getOperatorId, bo.getOperatorId());
        // 操作人昵称模糊筛选：走通用 UserService，不在 biz 模块直接写 sys_user 子查询
        if (StringUtils.isNotBlank(bo.getOperatorNickName())) {
            List<Long> operatorIds = userService.selectUserIdsByNickNameLike(bo.getOperatorNickName());
            lqw.in(BizFlowHistory::getOperatorId, operatorIds.isEmpty() ? List.of(-1L) : operatorIds);
        }
        lqw.eq(StringUtils.isNotBlank(bo.getAction()), BizFlowHistory::getAction, bo.getAction());
        lqw.eq(bo.getFromNodeId() != null, BizFlowHistory::getFromNodeId, bo.getFromNodeId());
        lqw.eq(bo.getToNodeId() != null, BizFlowHistory::getToNodeId, bo.getToNodeId());
        lqw.eq(StringUtils.isNotBlank(bo.getCommentContent()), BizFlowHistory::getCommentContent, bo.getCommentContent());
        return lqw;
    }
}
