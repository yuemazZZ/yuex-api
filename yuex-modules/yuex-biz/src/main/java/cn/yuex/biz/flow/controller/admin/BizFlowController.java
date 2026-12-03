package cn.yuex.biz.flow.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.yuex.biz.flow.domain.bo.BizFlowApproveBo;
import cn.yuex.biz.flow.domain.bo.BizFlowRejectBo;
import cn.yuex.biz.flow.domain.bo.BizFlowResubmitBo;
import cn.yuex.biz.flow.domain.bo.BizFlowStartBo;
import cn.yuex.biz.flow.domain.bo.BizFlowTransferBo;
import cn.yuex.biz.flow.domain.bo.FlowQueryBo;
import cn.yuex.biz.flow.domain.vo.BizFlowInstanceVo;
import cn.yuex.biz.flow.domain.vo.BizFlowNodeVo;
import cn.yuex.biz.flow.domain.vo.BizFlowTaskExtVo;
import cn.yuex.biz.flow.domain.vo.FlowTaskInfoVo;
import cn.yuex.biz.flow.domain.vo.NextApproverVo;
import cn.yuex.biz.flow.service.BizFlowService;
import cn.yuex.biz.flow.service.IBizFlowTaskExtService;
import cn.yuex.common.core.domain.R;
import cn.yuex.common.idempotent.annotation.RepeatSubmit;
import cn.yuex.common.log.annotation.Log;
import cn.yuex.common.log.enums.BusinessType;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 审批流接口（发起/同意/驳回/转办/待办/已办）
 *
 * @author yuex
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/flow")
public class BizFlowController {

    private final BizFlowService bizFlowService;
    private final IBizFlowTaskExtService bizFlowTaskExtService;

    /**
     * 发起流程
     */
    @SaCheckLogin
    @Log(title = "发起流程", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping("/start")
    public R<Long> start(@Validated @RequestBody BizFlowStartBo bo) {
        // 发起人只能是当前登录用户；该字段只供服务端内部指定（业务自动发起的流程以业务侧发起人为准）
        bo.setInitiatorId(null);
        return R.ok(bizFlowService.start(bo));
    }

    /**
     * 同意审批
     */
    @SaCheckLogin
    @Log(title = "审批流程", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PostMapping("/approve")
    public R<Void> approve(@Validated @RequestBody BizFlowApproveBo bo) {
        bizFlowService.approve(bo);
        return R.ok();
    }

    /**
     * 驳回
     */
    @SaCheckLogin
    @Log(title = "驳回流程", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PostMapping("/reject")
    public R<Void> reject(@Validated @RequestBody BizFlowRejectBo bo) {
        bizFlowService.reject(bo);
        return R.ok();
    }

    /**
     * 转办
     */
    @SaCheckLogin
    @Log(title = "转办流程", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PostMapping("/transfer")
    public R<Void> transfer(@Validated @RequestBody BizFlowTransferBo bo) {
        bizFlowService.transfer(bo);
        return R.ok();
    }

    /**
     * 重新提交（驳回至开始后，发起人复用原实例）
     */
    @SaCheckLogin
    @Log(title = "重新提交流程", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PostMapping("/resubmit")
    public R<Void> resubmit(@Validated @RequestBody BizFlowResubmitBo bo) {
        bizFlowService.resubmit(bo);
        return R.ok();
    }

    /**
     * 我的待办
     */
    @SaCheckLogin
    @GetMapping("/todo")
    public TableDataInfo<FlowTaskInfoVo> todo(FlowQueryBo bo, PageQuery pageQuery) {
        return bizFlowService.todoPage(bo, pageQuery);
    }

    /**
     * 我的已办
     */
    @SaCheckLogin
    @GetMapping("/done")
    public TableDataInfo<FlowTaskInfoVo> done(FlowQueryBo bo, PageQuery pageQuery) {
        return bizFlowService.donePage(bo, pageQuery);
    }

    /**
     * 我的发起
     */
    @SaCheckLogin
    @GetMapping("/initiated")
    public TableDataInfo<BizFlowInstanceVo> initiated(FlowQueryBo bo, PageQuery pageQuery) {
        return bizFlowService.initiatedPage(bo, pageQuery);
    }

    /**
     * 可驳回的目标节点列表
     */
    @SaCheckLogin
    @GetMapping("/rejectTargets/{taskId}")
    public R<List<BizFlowNodeVo>> rejectTargets(@PathVariable Long taskId) {
        return R.ok(bizFlowService.rejectTargets(taskId));
    }

    /**
     * 下一节点待指定审批人的候选池（下一节点未配置「由上一审批人指定」时返回 null）
     */
    @SaCheckLogin
    @GetMapping("/nextApprovers/{taskId}")
    public R<NextApproverVo> nextApprovers(@PathVariable Long taskId) {
        return R.ok(bizFlowService.nextApprovers(taskId));
    }

    /**
     * 根据流程实例ID获取流程链路
     */
    @SaCheckLogin
    @GetMapping("/chain/{instanceId}")
    public R<List<FlowTaskInfoVo>> chain(@PathVariable Long instanceId) {
        return R.ok(bizFlowService.chain(instanceId));
    }

    /**
     * 根据流程实例ID查询任务拓展列表
     */
    @SaCheckLogin
    @GetMapping("/taskExt/instance/{instanceId}")
    public R<List<BizFlowTaskExtVo>> taskExtByInstance(@PathVariable Long instanceId) {
        return R.ok(bizFlowTaskExtService.listByInstanceId(instanceId));
    }

    /**
     * 根据业务类型和业务ID查询任务拓展列表
     */
    @SaCheckLogin
    @GetMapping("/taskExt/business/{businessType}/{businessId}")
    public R<List<BizFlowTaskExtVo>> taskExtByBusiness(@PathVariable String businessType, @PathVariable String businessId) {
        return R.ok(bizFlowTaskExtService.listByBusiness(businessType, businessId));
    }

    /**
     * 撤销流程
     */
    @SaCheckLogin
    @Log(title = "撤销流程", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PostMapping("/cancel/{instanceId}")
    public R<Void> cancel(@PathVariable Long instanceId) {
        bizFlowService.cancel(instanceId);
        return R.ok();
    }

    /**
     * 撤销流程（按业务类型和业务ID）
     */
    @SaCheckLogin
    @Log(title = "撤销流程", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PostMapping("/cancel/{businessType}/{businessId}")
    public R<Void> cancel(@PathVariable String businessType, @PathVariable String businessId) {
        bizFlowService.cancel(businessType, businessId);
        return R.ok();
    }

}
