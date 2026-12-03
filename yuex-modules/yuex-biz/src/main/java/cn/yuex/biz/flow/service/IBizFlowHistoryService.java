package cn.yuex.biz.flow.service;

import cn.yuex.biz.flow.domain.bo.BizFlowHistoryBo;
import cn.yuex.biz.flow.domain.vo.BizFlowHistoryVo;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;

/**
 * 流程历史Service接口
 *
 * @author yuex
 * @date 2026-09-07
 */
public interface IBizFlowHistoryService {

    /**
     * 分页查询流程历史列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 流程历史分页列表
     */
    TableDataInfo<BizFlowHistoryVo> queryPageList(BizFlowHistoryBo bo, PageQuery pageQuery);
}
