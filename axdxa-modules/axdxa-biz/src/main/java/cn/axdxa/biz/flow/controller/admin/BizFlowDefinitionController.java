package cn.axdxa.biz.flow.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.axdxa.biz.flow.domain.bo.BizFlowDefinitionBo;
import cn.axdxa.biz.flow.domain.vo.BizFlowDefinitionVo;
import cn.axdxa.biz.flow.service.IBizFlowDefinitionService;
import cn.axdxa.common.core.domain.R;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.excel.utils.ExcelUtil;
import cn.axdxa.common.idempotent.annotation.RepeatSubmit;
import cn.axdxa.common.log.annotation.Log;
import cn.axdxa.common.log.enums.BusinessType;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.web.core.BaseController;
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
 * 流程定义
 *
 * @author axdxa
 * @date 2026-09-07
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/flow/flowDefinition")
public class BizFlowDefinitionController extends BaseController {

    private final IBizFlowDefinitionService bizFlowDefinitionService;

    /**
     * 查询流程定义列表
     */
    @SaCheckPermission("flow:flowDefinition:list")
    @GetMapping("/list")
    public TableDataInfo<BizFlowDefinitionVo> list(BizFlowDefinitionBo bo, PageQuery pageQuery) {
        return bizFlowDefinitionService.queryPageList(bo, pageQuery);
    }

    /**
     * 导出流程定义列表
     */
    @SaCheckPermission("flow:flowDefinition:export")
    @Log(title = "流程定义", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(BizFlowDefinitionBo bo, HttpServletResponse response) {
        List<BizFlowDefinitionVo> list = bizFlowDefinitionService.queryList(bo);
        ExcelUtil.exportExcel(list, "流程定义", BizFlowDefinitionVo.class, response);
    }

    /**
     * 获取流程定义详细信息
     *
     * @param definitionId 主键
     */
    @SaCheckPermission("flow:flowDefinition:query")
    @GetMapping("/{definitionId}")
    public R<BizFlowDefinitionVo> getInfo(@NotNull(message = "主键不能为空")
                                     @PathVariable Long definitionId) {
        return R.ok(bizFlowDefinitionService.queryById(definitionId));
    }

    /**
     * 新增流程定义
     */
    @SaCheckPermission("flow:flowDefinition:add")
    @Log(title = "流程定义", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated(AddGroup.class) @RequestBody BizFlowDefinitionBo bo) {
        return toAjax(bizFlowDefinitionService.insertByBo(bo));
    }

    /**
     * 修改流程定义
     */
    @SaCheckPermission("flow:flowDefinition:edit")
    @Log(title = "流程定义", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody BizFlowDefinitionBo bo) {
        return toAjax(bizFlowDefinitionService.updateByBo(bo));
    }

    /**
     * 新增流程定义版本（版本号自增 1）
     */
    @SaCheckPermission("flow:flowDefinition:add")
    @Log(title = "流程定义", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping("/createVersion")
    public R<Long> createVersion(@Validated(AddGroup.class) @RequestBody BizFlowDefinitionBo bo) {
        return R.ok(bizFlowDefinitionService.createVersion(bo));
    }

    /**
     * 查询流程定义的全部历史版本
     *
     * @param flowKey 流程标识
     */
    @SaCheckPermission("flow:flowDefinition:list")
    @GetMapping("/versions/{flowKey}")
    public R<List<BizFlowDefinitionVo>> versions(@PathVariable String flowKey) {
        return R.ok(bizFlowDefinitionService.listVersions(flowKey));
    }

    /**
     * 删除流程定义
     *
     * @param definitionIds 主键串
     */
    @SaCheckPermission("flow:flowDefinition:remove")
    @Log(title = "流程定义", businessType = BusinessType.DELETE)
    @DeleteMapping("/{definitionIds}")
    public R<Void> remove(@NotEmpty(message = "主键不能为空")
                          @PathVariable Long[] definitionIds) {
        return toAjax(bizFlowDefinitionService.deleteWithValidByIds(List.of(definitionIds), true));
    }
}
