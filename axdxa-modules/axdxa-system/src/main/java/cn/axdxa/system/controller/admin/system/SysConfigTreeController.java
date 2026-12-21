package cn.axdxa.system.controller.admin.system;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.lang.tree.Tree;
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
import cn.axdxa.system.domain.bo.SysConfigTreeBo;
import cn.axdxa.system.domain.vo.SysConfigTreeVo;
import cn.axdxa.system.service.ISysConfigTreeService;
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
 * 多级配置
 *
 * @author axdxa
 * @date 2026-09-20
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/configTree")
public class SysConfigTreeController extends BaseController {

    private final ISysConfigTreeService sysConfigTreeService;

    /**
     * 查询多级配置列表
     */
    @SaCheckPermission("system:configTree:list")
    @GetMapping("/list")
    public TableDataInfo<SysConfigTreeVo> list(SysConfigTreeBo bo, PageQuery pageQuery) {
        return sysConfigTreeService.queryPageList(bo, pageQuery);
    }

    /**
     * 查询多级配置树列表（不分页，返回扁平列表，前端 handleTree 组装成树；页面表格走这个）
     */
    @SaCheckPermission("system:configTree:list")
    @GetMapping("/treeList")
    public R<List<SysConfigTreeVo>> treeList(SysConfigTreeBo bo) {
        return R.ok(sysConfigTreeService.queryList(bo));
    }

    /**
     * 查询多级配置树形结构（后端建好树，节点键为 id/label/parentId/weight/children，下拉/级联直接用）
     *
     * <p>传 configType 返回该配置域的整棵树；传 id 返回以该节点为根的子树；都不传返回所有域的树。</p>
     */
    @SaCheckLogin
    @GetMapping("/tree")
    public R<List<Tree<Long>>> tree(SysConfigTreeBo bo) {
        return R.ok(sysConfigTreeService.queryTree(bo));
    }

    /**
     * 导出多级配置列表
     */
    @SaCheckPermission("system:configTree:export")
    @Log(title = "多级配置", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(SysConfigTreeBo bo, HttpServletResponse response) {
        List<SysConfigTreeVo> list = sysConfigTreeService.queryList(bo);
        ExcelUtil.exportExcel(list, "多级配置", SysConfigTreeVo.class, response);
    }

    /**
     * 获取多级配置详细信息
     *
     * @param id 主键
     */
    @SaCheckPermission("system:configTree:query")
    @GetMapping("/{id}")
    public R<SysConfigTreeVo> getInfo(@NotNull(message = "主键不能为空")
                                     @PathVariable Long id) {
        return R.ok(sysConfigTreeService.queryById(id));
    }

    /**
     * 新增多级配置
     */
    @SaCheckPermission("system:configTree:add")
    @Log(title = "多级配置", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated(AddGroup.class) @RequestBody SysConfigTreeBo bo) {
        return toAjax(sysConfigTreeService.insertByBo(bo));
    }

    /**
     * 修改多级配置
     */
    @SaCheckPermission("system:configTree:edit")
    @Log(title = "多级配置", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody SysConfigTreeBo bo) {
        return toAjax(sysConfigTreeService.updateByBo(bo));
    }

    /**
     * 删除多级配置
     *
     * @param ids 主键串
     */
    @SaCheckPermission("system:configTree:remove")
    @Log(title = "多级配置", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public R<Void> remove(@NotEmpty(message = "主键不能为空")
                          @PathVariable Long[] ids) {
        return toAjax(sysConfigTreeService.deleteWithValidByIds(List.of(ids), true));
    }

    /**
     * 刷新多级配置缓存
     */
    @SaCheckPermission("system:configTree:remove")
    @Log(title = "多级配置", businessType = BusinessType.CLEAN)
    @DeleteMapping("/refreshCache")
    public R<Void> refreshCache() {
        sysConfigTreeService.resetConfigTreeCache();
        return R.ok();
    }
}
