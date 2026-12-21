package cn.axdxa.biz.flow.service.impl;

import cn.axdxa.biz.flow.domain.BizFlowInstance;
import cn.axdxa.biz.flow.domain.BizFlowNode;
import cn.axdxa.biz.flow.domain.bo.BizFlowInstanceBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowInstanceVo;
import cn.axdxa.biz.flow.mapper.BizFlowInstanceMapper;
import cn.axdxa.biz.flow.mapper.BizFlowNodeMapper;
import cn.axdxa.biz.flow.service.IBizFlowInstanceService;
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

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 流程实例Service业务层处理
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class BizFlowInstanceServiceImpl implements IBizFlowInstanceService {

    private final BizFlowInstanceMapper baseMapper;
    private final BizFlowNodeMapper nodeMapper;
    private final UserService userService;

    /**
     * 查询流程实例
     *
     * @param instanceId 主键
     * @return 流程实例
     */
    @Override
    public BizFlowInstanceVo queryById(Long instanceId) {
        return baseMapper.selectVoById(instanceId);
    }

    /**
     * 分页查询流程实例列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 流程实例分页列表
     */
    @Override
    public TableDataInfo<BizFlowInstanceVo> queryPageList(BizFlowInstanceBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<BizFlowInstance> lqw = buildQueryWrapper(bo);
        Page<BizFlowInstanceVo> result = baseMapper.selectVoPage(pageQuery.build(), lqw);
        fillCurrentNodeNames(result.getRecords());
        return TableDataInfo.build(result);
    }

    /**
     * 查询符合条件的流程实例列表
     *
     * @param bo 查询条件
     * @return 流程实例列表
     */
    @Override
    public List<BizFlowInstanceVo> queryList(BizFlowInstanceBo bo) {
        LambdaQueryWrapper<BizFlowInstance> lqw = buildQueryWrapper(bo);
        List<BizFlowInstanceVo> list = baseMapper.selectVoList(lqw);
        fillCurrentNodeNames(list);
        return list;
    }

    /**
     * 批量反查当前节点名称（当前节点ID集合 → 节点名称，逗号分隔）
     */
    private void fillCurrentNodeNames(List<BizFlowInstanceVo> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        // 收集所有实例的当前节点ID
        Set<Long> nodeIds = new HashSet<>();
        list.forEach(vo -> {
            if (StringUtils.isNotBlank(vo.getCurrentNodeIds())) {
                Arrays.stream(vo.getCurrentNodeIds().split(","))
                    .map(String::trim)
                    .filter(StringUtils::isNotBlank)
                    .forEach(id -> nodeIds.add(Long.valueOf(id)));
            }
        });
        if (nodeIds.isEmpty()) {
            return;
        }
        // 批量反查节点名称
        Map<Long, String> nodeNameMap = nodeMapper.selectList(
            Wrappers.<BizFlowNode>lambdaQuery().in(BizFlowNode::getNodeId, nodeIds)).stream()
            .collect(Collectors.toMap(BizFlowNode::getNodeId, BizFlowNode::getNodeName));
        // 填充当前节点名称（多节点用「、」连接，同名去重）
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

    /**
     * 构建列表查询条件
     *
     * @param bo 查询条件
     * @return 查询条件
     */
    private LambdaQueryWrapper<BizFlowInstance> buildQueryWrapper(BizFlowInstanceBo bo) {
        LambdaQueryWrapper<BizFlowInstance> lqw = Wrappers.lambdaQuery();
        lqw.orderByDesc(BizFlowInstance::getStartTime);
        lqw.eq(bo.getDefinitionId() != null, BizFlowInstance::getDefinitionId, bo.getDefinitionId());
        lqw.eq(StringUtils.isNotBlank(bo.getBusinessType()), BizFlowInstance::getBusinessType, bo.getBusinessType());
        lqw.eq(StringUtils.isNotBlank(bo.getBusinessId()), BizFlowInstance::getBusinessId, bo.getBusinessId());
        // 标题用模糊匹配：页面 placeholder 是「请输入流程标题」，等值匹配会让部分标题查不到
        lqw.like(StringUtils.isNotBlank(bo.getTitle()), BizFlowInstance::getTitle, bo.getTitle());
        lqw.eq(bo.getInitiatorId() != null, BizFlowInstance::getInitiatorId, bo.getInitiatorId());
        // 发起人昵称模糊筛选：走通用 UserService，不在 biz 模块直接写 sys_user 子查询
        if (StringUtils.isNotBlank(bo.getInitiatorNickName())) {
            List<Long> initiatorIds = userService.selectUserIdsByNickNameLike(bo.getInitiatorNickName());
            lqw.in(BizFlowInstance::getInitiatorId, initiatorIds.isEmpty() ? List.of(-1L) : initiatorIds);
        }
        lqw.eq(StringUtils.isNotBlank(bo.getStatus()), BizFlowInstance::getStatus, bo.getStatus());
        lqw.eq(StringUtils.isNotBlank(bo.getCurrentNodeIds()), BizFlowInstance::getCurrentNodeIds, bo.getCurrentNodeIds());
        lqw.eq(bo.getStartTime() != null, BizFlowInstance::getStartTime, bo.getStartTime());
        // 发起时间范围（beginTime/endTime 作用于 start_time，前端实例页的时间筛选）
        lqw.ge(bo.getBeginTime() != null, BizFlowInstance::getStartTime, bo.getBeginTime());
        lqw.le(bo.getEndTime() != null, BizFlowInstance::getStartTime, bo.getEndTime());
        return lqw;
    }
}
