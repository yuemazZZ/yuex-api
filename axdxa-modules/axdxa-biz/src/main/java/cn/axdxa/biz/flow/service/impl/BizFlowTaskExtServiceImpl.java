package cn.axdxa.biz.flow.service.impl;

import cn.axdxa.biz.flow.domain.BizFlowInstance;
import cn.axdxa.biz.flow.domain.BizFlowTask;
import cn.axdxa.biz.flow.domain.BizFlowTaskExt;
import cn.axdxa.biz.flow.domain.vo.BizFlowTaskExtVo;
import cn.axdxa.biz.flow.mapper.BizFlowInstanceMapper;
import cn.axdxa.biz.flow.mapper.BizFlowTaskExtMapper;
import cn.axdxa.biz.flow.mapper.BizFlowTaskMapper;
import cn.axdxa.biz.flow.service.IBizFlowTaskExtService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 审批任务拓展（审批时上传的图片/附件等拓展数据）Service业务层处理
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class BizFlowTaskExtServiceImpl implements IBizFlowTaskExtService {

    private final BizFlowTaskExtMapper baseMapper;
    private final BizFlowTaskMapper taskMapper;
    private final BizFlowInstanceMapper instanceMapper;

    /**
     * 根据流程实例ID查询任务拓展列表
     *
     * @param instanceId 流程实例ID
     * @return 任务拓展列表
     */
    @Override
    public List<BizFlowTaskExtVo> listByInstanceId(Long instanceId) {
        // 拓展数据只挂在任务上，先按实例查出该实例的全部任务ID
        List<Long> taskIds = taskMapper.selectList(Wrappers.<BizFlowTask>lambdaQuery()
                .select(BizFlowTask::getTaskId)
                .eq(BizFlowTask::getInstanceId, instanceId))
            .stream()
            .map(BizFlowTask::getTaskId)
            .toList();
        if (taskIds.isEmpty()) {
            return new ArrayList<>();
        }
        return baseMapper.selectVoList(Wrappers.<BizFlowTaskExt>lambdaQuery()
            .in(BizFlowTaskExt::getTaskId, taskIds)
            .orderByAsc(BizFlowTaskExt::getExtId));
    }

    /**
     * 根据业务类型和业务ID查询任务拓展列表
     *
     * @param businessType 业务类型
     * @param businessId   业务主键ID
     * @return 任务拓展列表
     */
    @Override
    public List<BizFlowTaskExtVo> listByBusiness(String businessType, String businessId) {
        // 业务类型 + 业务ID 唯一确定一条流程实例
        BizFlowInstance instance = instanceMapper.selectOne(Wrappers.<BizFlowInstance>lambdaQuery()
            .eq(BizFlowInstance::getBusinessType, businessType)
            .eq(BizFlowInstance::getBusinessId, businessId)
            .last("limit 1"));
        if (instance == null) {
            return new ArrayList<>();
        }
        return listByInstanceId(instance.getInstanceId());
    }
}
