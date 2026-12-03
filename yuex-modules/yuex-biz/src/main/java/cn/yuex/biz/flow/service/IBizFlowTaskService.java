package cn.yuex.biz.flow.service;

import cn.yuex.biz.flow.domain.bo.BizFlowTaskBo;
import cn.yuex.biz.flow.domain.vo.BizFlowTaskVo;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;

/**
 * 流程任务（实例节点，承载待办/已办/审批链路）Service接口
 *
 * @author yuex
 * @date 2026-09-07
 */
public interface IBizFlowTaskService {

    /**
     * 分页查询流程任务（实例节点，承载待办/已办/审批链路）列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 流程任务（实例节点，承载待办/已办/审批链路）分页列表
     */
    TableDataInfo<BizFlowTaskVo> queryPageList(BizFlowTaskBo bo, PageQuery pageQuery);
}
