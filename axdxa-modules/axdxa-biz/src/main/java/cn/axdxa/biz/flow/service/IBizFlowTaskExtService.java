package cn.axdxa.biz.flow.service;

import cn.axdxa.biz.flow.domain.vo.BizFlowTaskExtVo;

import java.util.List;

/**
 * 审批任务拓展（审批时上传的图片/附件等拓展数据）Service接口
 *
 * @author axdxa
 * @date 2026-09-07
 */
public interface IBizFlowTaskExtService {

    /**
     * 根据流程实例ID查询任务拓展列表
     *
     * @param instanceId 流程实例ID
     * @return 任务拓展列表
     */
    List<BizFlowTaskExtVo> listByInstanceId(Long instanceId);

    /**
     * 根据业务类型和业务ID查询任务拓展列表
     *
     * @param businessType 业务类型
     * @param businessId   业务主键ID
     * @return 任务拓展列表
     */
    List<BizFlowTaskExtVo> listByBusiness(String businessType, String businessId);
}
