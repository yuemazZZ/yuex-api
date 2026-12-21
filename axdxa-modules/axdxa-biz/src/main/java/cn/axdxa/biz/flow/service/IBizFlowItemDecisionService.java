package cn.axdxa.biz.flow.service;

import cn.axdxa.biz.flow.domain.BizFlowTask;
import cn.axdxa.biz.flow.domain.vo.BizFlowItemDecisionVo;

import java.util.Collection;
import java.util.List;

/**
 * 流程条目判定 Service（通用：某任务对某业务条目的一次同意 / 驳回）
 *
 * @author axdxa
 * @date 2026-10-21
 */
public interface IBizFlowItemDecisionService {

    /**
     * 记录一条判定
     *
     * <p>同一任务对同一条目只允许一次判定（先查后插，并发重复由 {@code uk_task_item} 兜底）。</p>
     *
     * @param task        当前待办任务（须为待办状态）
     * @param itemId      业务条目ID
     * @param agreeFlag   是否同意（Y 同意 / N 驳回）
     * @param auditRemark 审批意见
     */
    void decide(BizFlowTask task, Long itemId, String agreeFlag, String auditRemark);

    /**
     * 查询某个流程实例当前一轮中，指定条目的全部判定
     *
     * <p>当前一轮 = 实例下未被逻辑删除的任务（重新提交会逻辑删除上一轮任务）。</p>
     *
     * @param instanceId 流程实例ID
     * @param itemIds    业务条目ID集合
     * @return 判定列表（按节点排序、判定顺序升序）
     */
    List<BizFlowItemDecisionVo> listCurrentRound(Long instanceId, Collection<Long> itemIds);

}
