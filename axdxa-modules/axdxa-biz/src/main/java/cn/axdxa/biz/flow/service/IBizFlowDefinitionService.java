package cn.axdxa.biz.flow.service;

import cn.axdxa.biz.flow.domain.bo.BizFlowDefinitionBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowDefinitionVo;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;

import java.util.Collection;
import java.util.List;

/**
 * 流程定义Service接口
 *
 * @author axdxa
 * @date 2026-09-07
 */
public interface IBizFlowDefinitionService {

    /**
     * 查询流程定义
     *
     * @param definitionId 主键
     * @return 流程定义
     */
    BizFlowDefinitionVo queryById(Long definitionId);

    /**
     * 分页查询流程定义列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 流程定义分页列表
     */
    TableDataInfo<BizFlowDefinitionVo> queryPageList(BizFlowDefinitionBo bo, PageQuery pageQuery);

    /**
     * 查询符合条件的流程定义列表
     *
     * @param bo 查询条件
     * @return 流程定义列表
     */
    List<BizFlowDefinitionVo> queryList(BizFlowDefinitionBo bo);

    /**
     * 新增流程定义
     *
     * @param bo 流程定义
     * @return 是否新增成功
     */
    Boolean insertByBo(BizFlowDefinitionBo bo);

    /**
     * 修改流程定义
     *
     * @param bo 流程定义
     * @return 是否修改成功
     */
    Boolean updateByBo(BizFlowDefinitionBo bo);

    /**
     * 新增流程定义版本（版本号自增 1，不校验 flowKey 重复）
     *
     * @param bo 流程定义（含节点）
     * @return 新版本流程定义ID
     */
    Long createVersion(BizFlowDefinitionBo bo);

    /**
     * 查询流程定义的全部历史版本
     *
     * @param flowKey 流程标识
     * @return 版本列表（按版本号倒序）
     */
    List<BizFlowDefinitionVo> listVersions(String flowKey);

    /**
     * 校验并批量删除流程定义信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
