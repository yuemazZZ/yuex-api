package cn.axdxa.biz.flow.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.axdxa.biz.flow.domain.bo.BizFlowHistoryBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowHistoryVo;
import cn.axdxa.biz.flow.service.IBizFlowHistoryService;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.web.core.BaseController;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程历史
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/flow/flowHistory")
public class BizFlowHistoryController extends BaseController {

    private final IBizFlowHistoryService bizFlowHistoryService;

    /**
     * 查询流程历史列表
     */
    @SaCheckPermission("flow:flowHistory:list")
    @GetMapping("/list")
    public TableDataInfo<BizFlowHistoryVo> list(BizFlowHistoryBo bo, PageQuery pageQuery) {
        return bizFlowHistoryService.queryPageList(bo, pageQuery);
    }
}
