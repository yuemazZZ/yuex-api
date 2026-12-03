package cn.yuex.system.controller.admin.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.yuex.common.core.domain.R;
import cn.yuex.common.core.validate.AddGroup;
import cn.yuex.common.core.validate.EditGroup;
import cn.yuex.common.idempotent.annotation.RepeatSubmit;
import cn.yuex.common.log.annotation.Log;
import cn.yuex.common.log.enums.BusinessType;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import cn.yuex.common.web.core.BaseController;
import cn.yuex.system.domain.bo.MyQuickEntryBo;
import cn.yuex.system.domain.bo.SysQuickEntryBo;
import cn.yuex.system.domain.vo.SysQuickEntryVo;
import cn.yuex.system.service.ISysQuickEntryService;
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
 * 常用功能
 *
 * <p>接口分两组：带 {@code @SaCheckPermission} 的是管理员维护条目目录；带 {@code /my} 前缀的
 * 是每个登录用户操作自己的个性化列表，<b>不能</b>加权限注解，否则未被分配
 * {@code system:quickEntry:*} 的普通用户会直接 403。</p>
 *
 * @author yuex
 * @date 2026-09-13
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/quickEntry")
public class SysQuickEntryController extends BaseController {

    private final ISysQuickEntryService quickEntryService;

    /**
     * 查询常用功能条目列表
     */
    @SaCheckPermission("system:quickEntry:list")
    @GetMapping("/list")
    public TableDataInfo<SysQuickEntryVo> list(SysQuickEntryBo bo, PageQuery pageQuery) {
        return quickEntryService.queryPageList(bo, pageQuery);
    }

    /**
     * 查询当前登录人首页实际展示的常用功能
     *
     * <p>路由 /my 与 /{entryId} 不冲突：Spring 的路径匹配优先精确字面量而非变量。</p>
     */
    @GetMapping("/my")
    public R<List<SysQuickEntryVo>> myEntries() {
        return R.ok(quickEntryService.queryMyEntries());
    }

    /**
     * 查询当前登录人可选的常用功能全集（供「编辑常用功能」弹窗展示可选项）
     */
    @GetMapping("/my/optional")
    public R<List<SysQuickEntryVo>> myOptional() {
        return R.ok(quickEntryService.queryMyOptional());
    }

    /**
     * 保存当前登录人的常用功能选择
     */
    @Log(title = "常用功能", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping("/my")
    public R<Void> saveMyEntries(@RequestBody MyQuickEntryBo bo) {
        return toAjax(quickEntryService.saveMyEntries(bo));
    }

    /**
     * 恢复当前登录人的常用功能为管理员配置的默认集
     */
    @Log(title = "常用功能", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @DeleteMapping("/my")
    public R<Void> resetMyEntries() {
        return toAjax(quickEntryService.resetMyEntries());
    }

    /**
     * 获取常用功能条目详细信息
     *
     * @param entryId 主键
     */
    @SaCheckPermission("system:quickEntry:query")
    @GetMapping("/{entryId}")
    public R<SysQuickEntryVo> getInfo(@NotNull(message = "主键不能为空")
                                      @PathVariable Long entryId) {
        return R.ok(quickEntryService.queryById(entryId));
    }

    /**
     * 新增常用功能条目
     */
    @SaCheckPermission("system:quickEntry:add")
    @Log(title = "常用功能", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated(AddGroup.class) @RequestBody SysQuickEntryBo bo) {
        return toAjax(quickEntryService.insertByBo(bo));
    }

    /**
     * 修改常用功能条目
     */
    @SaCheckPermission("system:quickEntry:edit")
    @Log(title = "常用功能", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody SysQuickEntryBo bo) {
        return toAjax(quickEntryService.updateByBo(bo));
    }

    /**
     * 删除常用功能条目
     *
     * @param entryIds 主键串
     */
    @SaCheckPermission("system:quickEntry:remove")
    @Log(title = "常用功能", businessType = BusinessType.DELETE)
    @DeleteMapping("/{entryIds}")
    public R<Void> remove(@NotEmpty(message = "主键不能为空")
                          @PathVariable Long[] entryIds) {
        return toAjax(quickEntryService.deleteWithValidByIds(List.of(entryIds), true));
    }
}
