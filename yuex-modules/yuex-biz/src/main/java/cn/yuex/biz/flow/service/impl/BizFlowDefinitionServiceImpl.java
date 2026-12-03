package cn.yuex.biz.flow.service.impl;

import cn.yuex.biz.flow.domain.BizFlowDefinition;
import cn.yuex.biz.flow.domain.BizFlowInstance;
import cn.yuex.biz.flow.domain.BizFlowNode;
import cn.yuex.biz.flow.domain.bo.BizFlowDefinitionBo;
import cn.yuex.biz.flow.domain.bo.BizFlowNodeBo;
import cn.yuex.biz.flow.domain.vo.BizFlowDefinitionVo;
import cn.yuex.biz.flow.enums.ApproveMode;
import cn.yuex.biz.flow.enums.FlowNodeType;
import cn.yuex.biz.flow.mapper.BizFlowDefinitionMapper;
import cn.yuex.biz.flow.mapper.BizFlowInstanceMapper;
import cn.yuex.biz.flow.mapper.BizFlowNodeMapper;
import cn.yuex.biz.flow.service.IBizFlowDefinitionService;
import cn.yuex.common.core.exception.ServiceException;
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
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 流程定义Service业务层处理
 *
 * @author yuex
 * @date 2026-09-07
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class BizFlowDefinitionServiceImpl implements IBizFlowDefinitionService {

    private final BizFlowDefinitionMapper baseMapper;
    private final BizFlowInstanceMapper instanceMapper;
    private final BizFlowNodeMapper nodeMapper;

    /**
     * 查询流程定义
     *
     * @param definitionId 主键
     * @return 流程定义
     */
    @Override
    public BizFlowDefinitionVo queryById(Long definitionId){
        return baseMapper.selectVoById(definitionId);
    }

    /**
     * 分页查询流程定义列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 流程定义分页列表
     */
    @Override
    public TableDataInfo<BizFlowDefinitionVo> queryPageList(BizFlowDefinitionBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<BizFlowDefinition> lqw = buildQueryWrapper(bo);
        Page<BizFlowDefinitionVo> result = baseMapper.selectVoPage(pageQuery.build(), lqw);
        return TableDataInfo.build(result);
    }

    /**
     * 查询符合条件的流程定义列表
     *
     * @param bo 查询条件
     * @return 流程定义列表
     */
    @Override
    public List<BizFlowDefinitionVo> queryList(BizFlowDefinitionBo bo) {
        LambdaQueryWrapper<BizFlowDefinition> lqw = buildQueryWrapper(bo);
        List<BizFlowDefinitionVo> list = baseMapper.selectVoList(lqw);
        return list;
    }

    private LambdaQueryWrapper<BizFlowDefinition> buildQueryWrapper(BizFlowDefinitionBo bo) {
        Map<String, Object> params = bo.getParams();
        LambdaQueryWrapper<BizFlowDefinition> lqw = Wrappers.lambdaQuery();
        lqw.orderByAsc(BizFlowDefinition::getDefinitionId);
        // 只查询每个 flowKey 的最高版本
        lqw.apply("version = (SELECT MAX(d2.version) FROM biz_flow_definition d2 WHERE d2.flow_key = biz_flow_definition.flow_key AND d2.del_flag = '0')");
        lqw.like(StringUtils.isNotBlank(bo.getFlowName()), BizFlowDefinition::getFlowName, bo.getFlowName());
        lqw.eq(StringUtils.isNotBlank(bo.getFlowKey()), BizFlowDefinition::getFlowKey, bo.getFlowKey());
        lqw.eq(StringUtils.isNotBlank(bo.getStatus()), BizFlowDefinition::getStatus, bo.getStatus());
        return lqw;
    }

    /**
     * 新增流程定义
     *
     * @param bo 流程定义
     * @return 是否新增成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean insertByBo(BizFlowDefinitionBo bo) {
        // 校验 flowKey 不可重复
        Long count = baseMapper.selectCount(
            Wrappers.<BizFlowDefinition>lambdaQuery().eq(BizFlowDefinition::getFlowKey, bo.getFlowKey()));
        if (count > 0) {
            throw new ServiceException("流程标识已存在，请使用新增版本");
        }
        BizFlowDefinition add = MapstructUtils.convert(bo, BizFlowDefinition.class);
        add.setVersion(1L);
        validEntityBeforeSave(add);
        baseMapper.insert(add);
        insertNodes(add.getDefinitionId(), bo.getNodes());
        bo.setDefinitionId(add.getDefinitionId());
        return true;
    }

    /**
     * 新增流程定义版本（版本号自增 1，不校验 flowKey 重复）
     *
     * @param bo 流程定义（含节点）
     * @return 新版本流程定义ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createVersion(BizFlowDefinitionBo bo) {
        // 查询同 flowKey 的最大版本号
        BizFlowDefinition latest = baseMapper.selectOne(
            Wrappers.<BizFlowDefinition>lambdaQuery()
                .eq(BizFlowDefinition::getFlowKey, bo.getFlowKey())
                .orderByDesc(BizFlowDefinition::getVersion)
                .last("limit 1"));
        if (latest == null) {
            throw new ServiceException("流程定义不存在");
        }
        BizFlowDefinition add = MapstructUtils.convert(bo, BizFlowDefinition.class);
        add.setDefinitionId(null);
        add.setVersion(latest.getVersion() + 1);
        baseMapper.insert(add);
        insertNodes(add.getDefinitionId(), bo.getNodes());
        return add.getDefinitionId();
    }

    /**
     * 查询流程定义的全部历史版本
     *
     * @param flowKey 流程标识
     * @return 版本列表（按版本号倒序）
     */
    @Override
    public List<BizFlowDefinitionVo> listVersions(String flowKey) {
        List<BizFlowDefinition> list = baseMapper.selectList(
            Wrappers.<BizFlowDefinition>lambdaQuery()
                .eq(BizFlowDefinition::getFlowKey, flowKey)
                .orderByDesc(BizFlowDefinition::getVersion));
        return MapstructUtils.convert(list, BizFlowDefinitionVo.class);
    }

    /**
     * 同时新增节点（审批节点 + 自动追加开始/结束节点，排序按顺序自动分配）
     */
    private void insertNodes(Long definitionId, List<BizFlowNodeBo> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            throw new ServiceException("请至少添加一个审批节点");
        }
        // 首个审批节点没有上一审批人可指定，配了也无法发起
        if ("1".equals(nodes.get(0).getPickAssignee())) {
            throw new ServiceException("首个审批节点不能由上一审批人指定");
        }
        // 1. 开始节点（排序固定为 1）
        insertFixedNode(definitionId, FlowNodeType.START, "开始", 1L);
        // 2. 审批节点（排序从 2 递增，按前端传入顺序流转）
        long sort = 2L;
        for (BizFlowNodeBo nodeBo : nodes) {
            BizFlowNode node = MapstructUtils.convert(nodeBo, BizFlowNode.class);
            node.setNodeId(null);
            node.setDefinitionId(definitionId);
            node.setNodeSort(sort++);
            nodeMapper.insert(node);
        }
        // 3. 结束节点（排序为最大审批节点 + 1）
        insertFixedNode(definitionId, FlowNodeType.END, "结束", sort);
    }

    /**
     * 新增固定类型节点（开始/结束）
     *
     * @param definitionId 流程定义ID
     * @param nodeType     节点类型
     * @param nodeName     节点名称
     * @param nodeSort     节点排序
     */
    private void insertFixedNode(Long definitionId, FlowNodeType nodeType, String nodeName, Long nodeSort) {
        BizFlowNode node = new BizFlowNode();
        node.setDefinitionId(definitionId);
        node.setNodeType(nodeType.getCode());
        node.setNodeName(nodeName);
        node.setNodeSort(nodeSort);
        node.setApproverType("");
        node.setApproverConfig("");
        node.setApproveMode(ApproveMode.SINGLE.getCode());
        node.setConditionExpr("");
        nodeMapper.insert(node);
    }

    /**
     * 修改流程定义
     *
     * @param bo 流程定义
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(BizFlowDefinitionBo bo) {
        BizFlowDefinition update = MapstructUtils.convert(bo, BizFlowDefinition.class);
        validEntityBeforeSave(update);
        return baseMapper.updateById(update) > 0;
    }

    /**
     * 保存前的数据校验
     */
    private void validEntityBeforeSave(BizFlowDefinition entity){
        //TODO 做一些数据校验,如唯一约束
    }

    /**
     * 校验并批量删除流程定义信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            Long instanceCount = instanceMapper.selectCount(Wrappers.<BizFlowInstance>lambdaQuery().in(BizFlowInstance::getDefinitionId, ids));
            if (instanceCount > 0) {
                throw new ServiceException("存在关联的流程实例，无法删除");
            }
        }
        // 级联删除该定义下的流程节点
        nodeMapper.delete(Wrappers.<BizFlowNode>lambdaQuery().in(BizFlowNode::getDefinitionId, ids));
        return baseMapper.deleteByIds(ids) > 0;
    }
}
