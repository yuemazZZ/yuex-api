package cn.axdxa.biz.flow.service.impl;

import cn.axdxa.biz.flow.domain.BizFlowDefinition;
import cn.axdxa.biz.flow.domain.BizFlowInstance;
import cn.axdxa.biz.flow.domain.BizFlowNode;
import cn.axdxa.biz.flow.domain.bo.BizFlowDefinitionBo;
import cn.axdxa.biz.flow.domain.bo.BizFlowNodeBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowDefinitionVo;
import cn.axdxa.biz.flow.enums.ApproveMode;
import cn.axdxa.biz.flow.enums.ApproverType;
import cn.axdxa.biz.flow.enums.FlowNodeType;
import cn.axdxa.biz.flow.mapper.BizFlowDefinitionMapper;
import cn.axdxa.biz.flow.mapper.BizFlowInstanceMapper;
import cn.axdxa.biz.flow.mapper.BizFlowNodeMapper;
import cn.axdxa.biz.flow.service.IBizFlowDefinitionService;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.MapstructUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import com.baomidou.lock.annotation.Lock4j;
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
 * @author axdxa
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
        add.setStatus(StringUtils.isBlank(add.getStatus()) ? "0" : add.getStatus());
        baseMapper.insert(add);
        insertNodes(add.getDefinitionId(), bo.getNodes());
        bo.setDefinitionId(add.getDefinitionId());
        return true;
    }

    /**
     * 新增流程定义版本（版本号自增 1，不校验 flowKey 重复）
     *
     * <p>按 flowKey 加锁，避免并发「新增版本」算出相同版本号。</p>
     *
     * @param bo 流程定义（含节点）
     * @return 新版本流程定义ID
     */
    @Override
    @Lock4j(keys = {"#bo.flowKey"})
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
        // 名称/标识未传时沿用上一版本，避免新版定义出现空字段
        add.setFlowName(StringUtils.isBlank(add.getFlowName()) ? latest.getFlowName() : add.getFlowName());
        add.setFlowKey(StringUtils.isBlank(add.getFlowKey()) ? latest.getFlowKey() : add.getFlowKey());
        add.setStatus(StringUtils.isBlank(add.getStatus()) ? "0" : add.getStatus());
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
     *
     * <p>前端传的是「审批节点列表」，开始/结束由服务端生成；这里显式校验节点内容，
     * 避免保存出「审批人为空/类型非法」的定义，直到发起时才暴露问题。</p>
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
        for (int i = 0; i < nodes.size(); i++) {
            BizFlowNodeBo nodeBo = nodes.get(i);
            validateApprovalNode(nodeBo, i + 1);
            BizFlowNode node = MapstructUtils.convert(nodeBo, BizFlowNode.class);
            node.setNodeId(null);
            node.setDefinitionId(definitionId);
            node.setNodeType(FlowNodeType.APPROVAL.getCode());
            node.setNodeSort(sort++);
            // 未配置审批方式时按单人处理，避免空值导致建链判定异常
            if (StringUtils.isBlank(node.getApproveMode())) {
                node.setApproveMode(ApproveMode.SINGLE.getCode());
            }
            if (StringUtils.isBlank(node.getPickAssignee())) {
                node.setPickAssignee("0");
            }
            nodeMapper.insert(node);
        }
        // 3. 结束节点（排序为最大审批节点 + 1）
        insertFixedNode(definitionId, FlowNodeType.END, "结束", sort);
    }

    /**
     * 校验单个审批节点配置
     *
     * @param nodeBo 节点入参
     * @param index  节点序号（从 1 开始，用于错误提示）
     */
    private void validateApprovalNode(BizFlowNodeBo nodeBo, int index) {
        if (nodeBo == null) {
            throw new ServiceException("第" + index + "个审批节点不能为空");
        }
        if (StringUtils.isBlank(nodeBo.getNodeName())) {
            throw new ServiceException("第" + index + "个审批节点名称不能为空");
        }
        String approverType = nodeBo.getApproverType();
        if (!ApproverType.USER.getCode().equals(approverType)
            && !ApproverType.ROLE.getCode().equals(approverType)
            && !ApproverType.EXPR.getCode().equals(approverType)) {
            throw new ServiceException("第" + index + "个审批节点的审批人类型不合法");
        }
        if (StringUtils.isBlank(nodeBo.getApproverConfig())) {
            throw new ServiceException("第" + index + "个审批节点的审批人配置不能为空");
        }
        String approveMode = nodeBo.getApproveMode();
        if (StringUtils.isNotBlank(approveMode)
            && !ApproveMode.SINGLE.getCode().equals(approveMode)
            && !ApproveMode.ALL.getCode().equals(approveMode)
            && !ApproveMode.ANY.getCode().equals(approveMode)) {
            throw new ServiceException("第" + index + "个审批节点的审批方式不合法");
        }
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
     * 修改流程定义（仅名称/状态/备注等主表字段；节点变更必须走「新增版本」）
     *
     * @param bo 流程定义
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(BizFlowDefinitionBo bo) {
        BizFlowDefinition exist = baseMapper.selectById(bo.getDefinitionId());
        if (exist == null) {
            throw new ServiceException("流程定义不存在");
        }
        if (bo.getNodes() != null && !bo.getNodes().isEmpty()) {
            throw new ServiceException("编辑流程定义不支持直接修改节点，请使用「新增版本」");
        }
        if (StringUtils.isNotBlank(bo.getStatus())
            && !"0".equals(bo.getStatus()) && !"1".equals(bo.getStatus())) {
            throw new ServiceException("流程定义状态不合法");
        }
        // flowKey 是业务引用的稳定标识：改成已被其它定义占用的标识会导致发起时串流程
        if (StringUtils.isNotBlank(bo.getFlowKey()) && !bo.getFlowKey().equals(exist.getFlowKey())) {
            Long count = baseMapper.selectCount(
                Wrappers.<BizFlowDefinition>lambdaQuery()
                    .eq(BizFlowDefinition::getFlowKey, bo.getFlowKey()));
            if (count > 0) {
                throw new ServiceException("流程标识已存在");
            }
        }
        BizFlowDefinition update = MapstructUtils.convert(bo, BizFlowDefinition.class);
        return baseMapper.updateById(update) > 0;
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
