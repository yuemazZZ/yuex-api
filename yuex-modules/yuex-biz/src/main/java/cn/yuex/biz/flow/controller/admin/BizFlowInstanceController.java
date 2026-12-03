package cn.yuex.biz.flow.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.yuex.biz.flow.domain.bo.BizFlowInstanceBo;
import cn.yuex.biz.flow.domain.vo.BizFlowInstanceVo;
import cn.yuex.biz.flow.service.IBizFlowInstanceService;
import cn.yuex.common.core.domain.R;
import cn.yuex.common.core.validate.AddGroup;
import cn.yuex.common.core.validate.EditGroup;
import cn.yuex.common.excel.utils.ExcelUtil;
import cn.yuex.common.idempotent.annotation.RepeatSubmit;
import cn.yuex.common.log.annotation.Log;
import cn.yuex.common.log.enums.BusinessType;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import cn.yuex.common.web.core.BaseController;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 流程实例
 *
 * @author yuex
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

    /**
     * 新增流程实例
     */
    @SaCheckPermission("flow:flowInstance:add")
    @Log(title = "流程实例", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated(AddGroup.class) @RequestBody BizFlowInstanceBo bo) {
        return toAjax(bizFlowInstanceService.insertByBo(bo));
    }

    /**
     * 修改流程实例
     */
    @SaCheckPermission("flow:flowInstance:edit")
    @Log(title = "流程实例", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody BizFlowInstanceBo bo) {
        return toAjax(bizFlowInstanceService.updateByBo(bo));
    }

    /**
     * 删除流程实例
     *
     * @param instanceIds 主键串
     */
    @SaCheckPermission("flow:flowInstance:remove")
    @Log(title = "流程实例", businessType = BusinessType.DELETE)
    @DeleteMapping("/{instanceIds}")
    public R<Void> remove(@NotEmpty(message = "主键不能为空")
                          @PathVariable Long[] instanceIds) {
        return toAjax(bizFlowInstanceService.deleteWithValidByIds(List.of(instanceIds), true));
    }
}
