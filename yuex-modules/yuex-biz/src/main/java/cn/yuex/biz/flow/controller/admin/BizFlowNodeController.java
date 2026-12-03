package cn.yuex.biz.flow.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.yuex.biz.flow.domain.bo.BizFlowNodeBo;
import cn.yuex.biz.flow.domain.vo.BizFlowNodeVo;
import cn.yuex.biz.flow.service.IBizFlowNodeService;
import cn.yuex.common.core.domain.R;
import cn.yuex.common.core.validate.EditGroup;
import cn.yuex.common.idempotent.annotation.RepeatSubmit;
import cn.yuex.common.log.annotation.Log;
import cn.yuex.common.log.enums.BusinessType;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import cn.yuex.common.web.core.BaseController;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程节点
 *
 * @author yuex
 * @date 2026-09-07
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/flow/flowNode")
public class BizFlowNodeController extends BaseController {

    private final IBizFlowNodeService bizFlowNodeService;

    /**
     * 查询流程节点列表
     */
    @SaCheckPermission("flow:flowNode:list")
    @GetMapping("/list")
    public TableDataInfo<BizFlowNodeVo> list(BizFlowNodeBo bo, PageQuery pageQuery) {
        return bizFlowNodeService.queryPageList(bo, pageQuery);
    }

    /**
     * 修改流程节点
     */
    @SaCheckPermission("flow:flowNode:edit")
    @Log(title = "流程节点", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody BizFlowNodeBo bo) {
        return toAjax(bizFlowNodeService.updateByBo(bo));
    }
}
