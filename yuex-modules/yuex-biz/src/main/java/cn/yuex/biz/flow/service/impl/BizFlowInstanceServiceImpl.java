package cn.yuex.biz.flow.service.impl;

import cn.yuex.biz.flow.domain.BizFlowInstance;
import cn.yuex.biz.flow.domain.BizFlowNode;
import cn.yuex.biz.flow.domain.bo.BizFlowInstanceBo;
import cn.yuex.biz.flow.domain.vo.BizFlowInstanceVo;
import cn.yuex.biz.flow.mapper.BizFlowInstanceMapper;
import cn.yuex.biz.flow.mapper.BizFlowNodeMapper;
import cn.yuex.biz.flow.service.IBizFlowInstanceService;
import cn.yuex.common.core.utils.MapstructUtils;
import cn.yuex.common.core.utils.StringUtils;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 流程实例Service业务层处理
 *
 * @author yuex
 * @date 2026-09-07
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class BizFlowInstanceServiceImpl implements IBizFlowInstanceService {

    private final BizFlowInstanceMapper baseMapper;
    private final BizFlowNodeMapper nodeMapper;

    /**
     * 查询流程实例
     *
     * @param instanceId 主键
     * @return 流程实例
     */
    @Override
    public BizFlowInstanceVo queryById(Long instanceId){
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

    private LambdaQueryWrapper<BizFlowInstance> buildQueryWrapper(BizFlowInstanceBo bo) {
        Map<String, Object> params = bo.getParams();
        LambdaQueryWrapper<BizFlowInstance> lqw = Wrappers.lambdaQuery();
        lqw.orderByAsc(BizFlowInstance::getInstanceId);
        lqw.eq(bo.getDefinitionId() != null, BizFlowInstance::getDefinitionId, bo.getDefinitionId());
        lqw.eq(StringUtils.isNotBlank(bo.getBusinessType()), BizFlowInstance::getBusinessType, bo.getBusinessType());
        lqw.eq(StringUtils.isNotBlank(bo.getBusinessId()), BizFlowInstance::getBusinessId, bo.getBusinessId());
        lqw.eq(StringUtils.isNotBlank(bo.getTitle()), BizFlowInstance::getTitle, bo.getTitle());
        lqw.eq(bo.getInitiatorId() != null, BizFlowInstance::getInitiatorId, bo.getInitiatorId());
        // 发起人昵称模糊筛选
        lqw.apply(StringUtils.isNotBlank(bo.getInitiatorNickName()),
            "initiator_id IN (SELECT user_id FROM sys_user WHERE nick_name LIKE CONCAT('%', {0}, '%'))",
            bo.getInitiatorNickName());
        lqw.eq(StringUtils.isNotBlank(bo.getStatus()), BizFlowInstance::getStatus, bo.getStatus());
        lqw.eq(StringUtils.isNotBlank(bo.getCurrentNodeIds()), BizFlowInstance::getCurrentNodeIds, bo.getCurrentNodeIds());
        lqw.eq(bo.getStartTime() != null, BizFlowInstance::getStartTime, bo.getStartTime());
        lqw.eq(bo.getEndTime() != null, BizFlowInstance::getEndTime, bo.getEndTime());
        return lqw;
    }

    /**
     * 新增流程实例
     *
     * @param bo 流程实例
     * @return 是否新增成功
     */
    @Override
    public Boolean insertByBo(BizFlowInstanceBo bo) {
        BizFlowInstance add = MapstructUtils.convert(bo, BizFlowInstance.class);
        validEntityBeforeSave(add);
        boolean flag = baseMapper.insert(add) > 0;
        if (flag) {
            bo.setInstanceId(add.getInstanceId());
        }
        return flag;
    }

    /**
     * 修改流程实例
     *
     * @param bo 流程实例
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(BizFlowInstanceBo bo) {
        BizFlowInstance update = MapstructUtils.convert(bo, BizFlowInstance.class);
        validEntityBeforeSave(update);
        return baseMapper.updateById(update) > 0;
    }

    /**
     * 保存前的数据校验
     */
    private void validEntityBeforeSave(BizFlowInstance entity){
        //TODO 做一些数据校验,如唯一约束
    }

    /**
     * 校验并批量删除流程实例信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if(isValid){
            //TODO 做一些业务上的校验,判断是否需要校验
        }
        return baseMapper.deleteByIds(ids) > 0;
    }
}
