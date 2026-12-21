package cn.axdxa.biz.flow.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.axdxa.biz.flow.domain.bo.BizFlowInstanceBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowInstanceVo;
import cn.axdxa.biz.flow.service.IBizFlowInstanceService;
import cn.axdxa.common.core.domain.R;
import cn.axdxa.common.excel.utils.ExcelUtil;
import cn.axdxa.common.log.annotation.Log;
import cn.axdxa.common.log.enums.BusinessType;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.web.core.BaseController;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 流程实例
 *
 * <p>只保留监控所需的 list / get / export：实例的增改删一律由引擎（发起/审批/撤销/重走）驱动，
 * 不开放管理端直接改状态或删除实例（会绕过状态机，且逻辑删除会让业务主键永久无法再次发起）。</p>
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/flow/flowInstance")
public class BizFlowInstanceController extends BaseController {

    private final IBizFlowInstanceService bizFlowInstanceService;

    /**
     * 查询流程实例列表
     */
    @SaCheckPermission("flow:flowInstance:list")
    @GetMapping("/list")
    public TableDataInfo<BizFlowInstanceVo> list(BizFlowInstanceBo bo, PageQuery pageQuery) {
        return bizFlowInstanceService.queryPageList(bo, pageQuery);
    }

    /**
     * 导出流程实例列表
     */
    @SaCheckPermission("flow:flowInstance:export")
    @Log(title = "流程实例", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(BizFlowInstanceBo bo, HttpServletResponse response) {
        List<BizFlowInstanceVo> list = bizFlowInstanceService.queryList(bo);
        ExcelUtil.exportExcel(list, "流程实例", BizFlowInstanceVo.class, response);
    }

    /**
     * 获取流程实例详细信息
     *
     * @param instanceId 主键
     */
    @SaCheckPermission("flow:flowInstance:query")
    @GetMapping("/{instanceId}")
    public R<BizFlowInstanceVo> getInfo(@NotNull(message = "主键不能为空")
                                 @PathVariable Long instanceId) {
        return R.ok(bizFlowInstanceService.queryById(instanceId));
    }
}
