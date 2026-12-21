package cn.axdxa.system.controller.admin.system;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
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
import cn.axdxa.system.domain.bo.SysMessageBo;
import cn.axdxa.system.domain.vo.SysMessageVo;
import cn.axdxa.system.service.ISysMessageService;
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
 * 消息通知
 *
 * @author axdxa
 * @date 2026-09-08
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/message")
public class SysMessageController extends BaseController {

    private final ISysMessageService sysMessageService;

    /**
     * 查询消息通知列表
     */
    @SaCheckPermission("system:message:list")
    @GetMapping("/list")
    public TableDataInfo<SysMessageVo> list(SysMessageBo bo, PageQuery pageQuery) {
        return sysMessageService.queryPageList(bo, pageQuery);
    }

    /**
     * 导出消息通知列表
     */
    @SaCheckPermission("system:message:export")
    @Log(title = "消息通知", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(SysMessageBo bo, HttpServletResponse response) {
        List<SysMessageVo> list = sysMessageService.queryList(bo);
        ExcelUtil.exportExcel(list, "消息通知", SysMessageVo.class, response);
    }

    /**
     * 查询我的消息列表（仅本人，首页与「消息通知」页共用）
     *
     * <p>只要求登录、不校验权限：消息是发给每个用户的（如流程待办提醒），收件人未必有消息管理权限，
     * 加了权限反而会让普通用户看不到自己的消息。</p>
     */
    @SaCheckLogin
    @GetMapping("/my")
    public TableDataInfo<SysMessageVo> my(SysMessageBo bo, PageQuery pageQuery) {
        return sysMessageService.queryMyPageList(bo, pageQuery);
    }

    /**
     * 标记我的某条消息为已读
     *
     * @param messageId 主键
     */
    @SaCheckLogin
    @PutMapping("/read/{messageId}")
    public R<Void> read(@NotNull(message = "主键不能为空")
                        @PathVariable Long messageId) {
        sysMessageService.read(messageId);
        return R.ok();
    }

    /**
     * 标记我的全部未读消息为已读
     */
    @SaCheckLogin
    @PutMapping("/readAll")
    public R<Void> readAll() {
        sysMessageService.readAll();
        return R.ok();
    }

    /**
     * 获取消息通知详细信息
     *
     * @param messageId 主键
     */
    @SaCheckPermission("system:message:query")
    @GetMapping("/{messageId}")
    public R<SysMessageVo> getInfo(@NotNull(message = "主键不能为空")
                                     @PathVariable Long messageId) {
        return R.ok(sysMessageService.queryById(messageId));
    }

    /**
     * 新增消息通知
     */
    @SaCheckPermission("system:message:add")
    @Log(title = "消息通知", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated(AddGroup.class) @RequestBody SysMessageBo bo) {
        return toAjax(sysMessageService.insertByBo(bo));
    }

    /**
     * 修改消息通知
     */
    @SaCheckPermission("system:message:edit")
    @Log(title = "消息通知", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody SysMessageBo bo) {
        return toAjax(sysMessageService.updateByBo(bo));
    }

    /**
     * 删除消息通知
     *
     * @param messageIds 主键串
     */
    @SaCheckPermission("system:message:remove")
    @Log(title = "消息通知", businessType = BusinessType.DELETE)
    @DeleteMapping("/{messageIds}")
    public R<Void> remove(@NotEmpty(message = "主键不能为空")
                          @PathVariable Long[] messageIds) {
        return toAjax(sysMessageService.deleteWithValidByIds(List.of(messageIds), true));
    }
}
