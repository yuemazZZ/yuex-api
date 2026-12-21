package cn.axdxa.biz.flow.service.impl;

import cn.axdxa.biz.flow.domain.BizFlowInstance;
import cn.axdxa.biz.flow.domain.BizFlowNode;
import cn.axdxa.biz.flow.domain.bo.BizFlowNodeBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowNodeVo;
import cn.axdxa.biz.flow.enums.ApproveMode;
import cn.axdxa.biz.flow.enums.ApproverType;
import cn.axdxa.biz.flow.enums.FlowInstanceStatus;
import cn.axdxa.biz.flow.enums.FlowNodeType;
import cn.axdxa.biz.flow.mapper.BizFlowInstanceMapper;
import cn.axdxa.biz.flow.mapper.BizFlowNodeMapper;
import cn.axdxa.biz.flow.service.IBizFlowNodeService;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.MapstructUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 流程节点Service业务层处理
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class BizFlowNodeServiceImpl implements IBizFlowNodeService {

    private final BizFlowNodeMapper baseMapper;
    private final BizFlowInstanceMapper instanceMapper;

    /**
     * 分页查询流程节点列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 流程节点分页列表
     */
    @Override
    public TableDataInfo<BizFlowNodeVo> queryPageList(BizFlowNodeBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<BizFlowNode> lqw = buildQueryWrapper(bo);
        Page<BizFlowNodeVo> result = baseMapper.selectVoPage(pageQuery.build(), lqw);
        return TableDataInfo.build(result);
    }

    /**
     * 构建列表查询条件
     *
     * @param bo 查询条件
     * @return 查询条件
     */
    private LambdaQueryWrapper<BizFlowNode> buildQueryWrapper(BizFlowNodeBo bo) {
        LambdaQueryWrapper<BizFlowNode> lqw = Wrappers.lambdaQuery();
        lqw.orderByAsc(BizFlowNode::getNodeSort);
        lqw.eq(bo.getDefinitionId() != null, BizFlowNode::getDefinitionId, bo.getDefinitionId());
        lqw.like(StringUtils.isNotBlank(bo.getNodeName()), BizFlowNode::getNodeName, bo.getNodeName());
        lqw.eq(StringUtils.isNotBlank(bo.getNodeType()), BizFlowNode::getNodeType, bo.getNodeType());
        lqw.eq(bo.getNodeSort() != null, BizFlowNode::getNodeSort, bo.getNodeSort());
        lqw.eq(StringUtils.isNotBlank(bo.getApproverType()), BizFlowNode::getApproverType, bo.getApproverType());
        lqw.eq(StringUtils.isNotBlank(bo.getApproverConfig()), BizFlowNode::getApproverConfig, bo.getApproverConfig());
        lqw.eq(StringUtils.isNotBlank(bo.getApproveMode()), BizFlowNode::getApproveMode, bo.getApproveMode());
        lqw.eq(StringUtils.isNotBlank(bo.getConditionExpr()), BizFlowNode::getConditionExpr, bo.getConditionExpr());
        return lqw;
    }

    /**
     * 修改流程节点
     *
     * <p>节点是「活配置」：在途实例引用的是同一批节点行，改排序/审批人/条件会立即影响进行中的流程。
     * 因此在存在进行中实例时只允许改名称/备注，配置类字段必须通过「新增版本」发布。</p>
     *
     * @param bo 流程节点
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(BizFlowNodeBo bo) {
        BizFlowNode exist = baseMapper.selectById(bo.getNodeId());
        if (exist == null) {
            throw new ServiceException("流程节点不存在");
        }
        if (StringUtils.isBlank(bo.getNodeName())) {
            throw new ServiceException("节点名称不能为空");
        }
        // 只做合法性校验，不允许通过该接口改节点类型（开始/结束由服务端维护）
        if (StringUtils.isNotBlank(bo.getNodeType())
            && !bo.getNodeType().equals(exist.getNodeType())) {
            throw new ServiceException("不允许修改节点类型");
        }
        if (StringUtils.isNotBlank(bo.getApproveMode())
            && !ApproveMode.SINGLE.getCode().equals(bo.getApproveMode())
            && !ApproveMode.ALL.getCode().equals(bo.getApproveMode())
            && !ApproveMode.ANY.getCode().equals(bo.getApproveMode())) {
            throw new ServiceException("审批方式不合法");
        }
        if (StringUtils.isNotBlank(bo.getApproverType())
            && !ApproverType.USER.getCode().equals(bo.getApproverType())
            && !ApproverType.ROLE.getCode().equals(bo.getApproverType())
            && !ApproverType.EXPR.getCode().equals(bo.getApproverType())) {
            throw new ServiceException("审批人类型不合法");
        }
        boolean configChanged = !Objects.equals(exist.getNodeSort(), bo.getNodeSort())
            || !Objects.equals(exist.getApproverType(), bo.getApproverType())
            || !Objects.equals(exist.getApproverConfig(), bo.getApproverConfig())
            || !Objects.equals(exist.getApproveMode(), bo.getApproveMode())
            || !Objects.equals(exist.getPickAssignee(), bo.getPickAssignee())
            || !Objects.equals(exist.getConditionExpr(), bo.getConditionExpr());
        if (configChanged) {
            Long running = instanceMapper.selectCount(
                Wrappers.<BizFlowInstance>lambdaQuery()
                    .eq(BizFlowInstance::getDefinitionId, exist.getDefinitionId())
                    .eq(BizFlowInstance::getStatus, FlowInstanceStatus.RUNNING.getCode()));
            if (running != null && running > 0) {
                throw new ServiceException("该流程定义存在进行中的实例，不能修改节点配置（仅可修改节点名称/备注）");
            }
        }
        BizFlowNode update = MapstructUtils.convert(bo, BizFlowNode.class);
        // 未传的配置字段不要被覆盖：updateById 只更新非 null 字段，这里显式清掉不允许改的字段
        update.setNodeType(null);
        update.setDefinitionId(null);
        return baseMapper.updateById(update) > 0;
    }
}
