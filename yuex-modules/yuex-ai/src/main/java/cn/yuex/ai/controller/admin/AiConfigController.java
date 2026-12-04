package cn.yuex.ai.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.domain.bo.AiConfigBo;
import cn.yuex.ai.domain.vo.AiConfigVo;
import cn.yuex.ai.service.IAiConfigService;
import cn.yuex.common.core.domain.R;
import cn.yuex.common.core.validate.AddGroup;
import cn.yuex.common.core.validate.EditGroup;
import cn.yuex.common.idempotent.annotation.RepeatSubmit;
import cn.yuex.common.log.annotation.Log;
import cn.yuex.common.log.enums.BusinessType;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import cn.yuex.common.web.core.BaseController;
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
 * AI 配置（管理端）
 *
 * <p>地址、密钥、模型、提示词、采样与召回参数存在 {@code biz_ai_config}，按场景各配一套；
 * 功能总开关仍在「参数设置」的 {@code ai.enabled}。权限点 {@code ai:config:*} 需要在
 * 菜单管理里配置后才会授予非超管角色。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping(AiConstants.ADMIN_API_PREFIX + "/config")
public class AiConfigController extends BaseController {

    private final IAiConfigService configService;

    /**
     * 查询 AI 配置列表
     */
    @SaCheckPermission("ai:config:list")
    @GetMapping("/list")
    public TableDataInfo<AiConfigVo> list(AiConfigBo bo, PageQuery pageQuery) {
        return configService.queryPageList(bo, pageQuery);
    }

    /**
     * 获取 AI 配置详情
     *
     * @param configId 配置ID
     */
    @SaCheckPermission("ai:config:query")
    @GetMapping("/{configId}")
    public R<AiConfigVo> getInfo(@NotNull(message = "配置ID不能为空")
                                 @PathVariable Long configId) {
        return R.ok(configService.queryById(configId));
    }

    /**
     * 新增 AI 配置
     */
    @SaCheckPermission("ai:config:add")
    @Log(title = "AI配置", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated(AddGroup.class) @RequestBody AiConfigBo bo) {
        return toAjax(configService.insertByBo(bo));
    }

    /**
     * 修改 AI 配置
     *
     * <p>密钥留空表示不修改，避免表单回显密钥后再保存把密钥清空。</p>
     */
    @SaCheckPermission("ai:config:edit")
    @Log(title = "AI配置", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody AiConfigBo bo) {
        return toAjax(configService.updateByBo(bo));
    }

    /**
     * 删除 AI 配置
     *
     * @param configIds 配置ID串
     */
    @SaCheckPermission("ai:config:remove")
    @Log(title = "AI配置", businessType = BusinessType.DELETE)
    @DeleteMapping("/{configIds}")
    public R<Void> remove(@NotEmpty(message = "配置ID不能为空")
                          @PathVariable Long[] configIds) {
        return toAjax(configService.deleteByIds(List.of(configIds)));
    }

}
