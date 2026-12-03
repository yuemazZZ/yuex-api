package cn.yuex.biz.flow.service;

import cn.yuex.biz.flow.domain.bo.BizFlowInstanceBo;
import cn.yuex.biz.flow.domain.vo.BizFlowInstanceVo;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;

import java.util.Collection;
import java.util.List;

/**
 * 流程实例Service接口
 *
 * @author yuex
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

    /**
     * 新增流程实例
     *
     * @param bo 流程实例
     * @return 是否新增成功
     */
    Boolean insertByBo(BizFlowInstanceBo bo);

    /**
     * 修改流程实例
     *
     * @param bo 流程实例
     * @return 是否修改成功
     */
    Boolean updateByBo(BizFlowInstanceBo bo);

    /**
     * 校验并批量删除流程实例信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
