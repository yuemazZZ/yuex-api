package cn.yuex.biz.flow.service;

import cn.yuex.biz.flow.domain.bo.BizFlowNodeBo;
import cn.yuex.biz.flow.domain.vo.BizFlowNodeVo;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;

/**
 * 流程节点Service接口
 *
 * @author yuex
 * @date 2026-09-07
 */
public interface IBizFlowNodeService {

    /**
     * 分页查询流程节点列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 流程节点分页列表
     */
    TableDataInfo<BizFlowNodeVo> queryPageList(BizFlowNodeBo bo, PageQuery pageQuery);

    /**
     * 修改流程节点
     *
     * @param bo 流程节点
     * @return 是否修改成功
     */
    Boolean updateByBo(BizFlowNodeBo bo);
}
