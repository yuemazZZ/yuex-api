package cn.yuex.biz.flow.service.impl;

import cn.yuex.biz.flow.domain.BizFlowNode;
import cn.yuex.biz.flow.domain.bo.BizFlowNodeBo;
import cn.yuex.biz.flow.domain.vo.BizFlowNodeVo;
import cn.yuex.biz.flow.mapper.BizFlowNodeMapper;
import cn.yuex.biz.flow.service.IBizFlowNodeService;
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

import java.util.Map;

/**
 * 流程节点Service业务层处理
 *
 * @author yuex
 * @date 2026-09-07
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class BizFlowNodeServiceImpl implements IBizFlowNodeService {

    private final BizFlowNodeMapper baseMapper;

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

    private LambdaQueryWrapper<BizFlowNode> buildQueryWrapper(BizFlowNodeBo bo) {
        Map<String, Object> params = bo.getParams();
        LambdaQueryWrapper<BizFlowNode> lqw = Wrappers.lambdaQuery();
        lqw.orderByAsc(BizFlowNode::getNodeId);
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
     * @param bo 流程节点
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(BizFlowNodeBo bo) {
        BizFlowNode update = MapstructUtils.convert(bo, BizFlowNode.class);
        validEntityBeforeSave(update);
        return baseMapper.updateById(update) > 0;
    }

    /**
     * 保存前的数据校验
     */
    private void validEntityBeforeSave(BizFlowNode entity){
        //TODO 做一些数据校验,如唯一约束
    }
}
