package cn.axdxa.biz.flow.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.axdxa.biz.flow.domain.bo.BizFlowTaskBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowTaskVo;
import cn.axdxa.biz.flow.service.IBizFlowTaskService;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.web.core.BaseController;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程任务（实例节点，承载待办/已办/审批链路）
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/flow/flowTask")
public class BizFlowTaskController extends BaseController {

    private final IBizFlowTaskService bizFlowTaskService;

    /**
     * 查询流程任务（实例节点，承载待办/已办/审批链路）列表
     */
    @SaCheckPermission("flow:flowTask:list")
    @GetMapping("/list")
    public TableDataInfo<BizFlowTaskVo> list(BizFlowTaskBo bo, PageQuery pageQuery) {
        return bizFlowTaskService.queryPageList(bo, pageQuery);
    }
}
