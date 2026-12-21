package cn.axdxa.biz.flow.service;

import cn.axdxa.biz.flow.domain.bo.BizFlowInstanceBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowInstanceVo;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;

import java.util.List;

/**
 * 流程实例Service接口
 *
 * <p>实例由引擎驱动（发起/审批/驳回/重走/撤销），管理端只提供查询与导出，不提供增改删。</p>
 *
 * @author axdxa
 * @date 2026-09-07
 */
public interface IBizFlowInstanceService {

    /**
     * 查询流程实例
     *
     * @param instanceId 主键
     * @return 流程实例
     */
    BizFlowInstanceVo queryById(Long instanceId);

    /**
     * 分页查询流程实例列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 流程实例分页列表
     */
    TableDataInfo<BizFlowInstanceVo> queryPageList(BizFlowInstanceBo bo, PageQuery pageQuery);

    /**
     * 查询符合条件的流程实例列表
     *
     * @param bo 查询条件
     * @return 流程实例列表
     */
    List<BizFlowInstanceVo> queryList(BizFlowInstanceBo bo);
}
