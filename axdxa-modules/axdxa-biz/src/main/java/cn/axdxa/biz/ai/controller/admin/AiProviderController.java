package cn.axdxa.biz.ai.controller.admin;

import cn.axdxa.biz.ai.domain.bo.AiProviderBo;
import cn.axdxa.biz.ai.domain.bo.AiProviderCredentialBo;
import cn.axdxa.biz.ai.domain.bo.AiProviderQueryBo;
import cn.axdxa.biz.ai.domain.bo.AiProviderStatusBo;
import cn.axdxa.biz.ai.domain.vo.AiProviderVo;
import cn.axdxa.biz.ai.service.IAiProviderService;
import cn.axdxa.common.core.domain.R;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.idempotent.annotation.RepeatSubmit;
import cn.axdxa.common.log.annotation.Log;
import cn.axdxa.common.log.enums.BusinessType;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.web.core.BaseController;
import cn.dev33.satoken.annotation.SaCheckPermission;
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
 * AI 模型供应商管理端控制器
 *
 * <p>供应商基础信息与凭据分离：新增/修改接口不接收密钥；凭据仅支持写入/清空，任何接口都不返回密文或明文。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/ai/provider")
public class AiProviderController extends BaseController {

    /**
     * AI 供应商业务服务
     */
    private final IAiProviderService aiProviderService;

    /**
     * 查询供应商列表
     *
     * @param bo        查询条件（providerName 模糊、protocol、status 精确）
     * @param pageQuery 分页参数
     * @return 供应商分页列表（不含凭据密文）
     */
    @SaCheckPermission("ai:provider:list")
    @GetMapping("/list")
    public TableDataInfo<AiProviderVo> list(AiProviderQueryBo bo, PageQuery pageQuery) {
        return aiProviderService.queryPageList(bo, pageQuery);
    }

    /**
     * 获取供应商详情
     *
     * @param providerId 供应商ID
     * @return 供应商详情（仅 hasCredential 与掩码提示，不含密文/明文）
     */
    @SaCheckPermission("ai:provider:query")
    @GetMapping("/{providerId}")
    public R<AiProviderVo> getInfo(@NotNull(message = "供应商ID不能为空") @PathVariable Long providerId) {
        return R.ok(aiProviderService.queryById(providerId));
    }

    /**
     * 新增供应商基础信息（强制新建为停用，不接受密钥）
     *
     * @param bo 供应商基础信息
     * @return 新增的供应商ID
     */
    @SaCheckPermission("ai:provider:add")
    @Log(title = "AI 供应商", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Long> add(@Validated(AddGroup.class) @RequestBody AiProviderBo bo) {
        return R.ok(aiProviderService.insertByBo(bo));
    }

    /**
     * 修改供应商基础信息（不修改状态与凭据）
     *
     * @param bo 供应商基础信息（含 providerId）
     * @return 操作结果
     */
    @SaCheckPermission("ai:provider:edit")
    @Log(title = "AI 供应商", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody AiProviderBo bo) {
        aiProviderService.updateByBo(bo);
        return R.ok();
    }

    /**
     * 启用/停用供应商
     *
     * @param bo 供应商ID与目标状态
     * @return 操作结果
     */
    @SaCheckPermission("ai:provider:edit")
    @Log(title = "AI 供应商", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping("/changeStatus")
    public R<Void> changeStatus(@Validated @RequestBody AiProviderStatusBo bo) {
        aiProviderService.changeStatus(bo);
        return R.ok();
    }

    /**
     * 删除供应商（单个或逗号分隔多个）
     *
     * @param providerIds 供应商ID数组
     * @return 操作结果
     */
    @SaCheckPermission("ai:provider:remove")
    @Log(title = "AI 供应商", businessType = BusinessType.DELETE)
    @RepeatSubmit()
    @DeleteMapping("/{providerIds}")
    public R<Void> remove(@NotEmpty(message = "供应商ID不能为空") @PathVariable Long[] providerIds) {
        aiProviderService.deleteByIds(List.of(providerIds));
        return R.ok();
    }

    /**
     * 保存/轮换供应商 API Key（只写不读；操作日志不记录请求与响应数据，避免密钥进入 sys_oper_log）
     *
     * @param providerId 供应商ID
     * @param bo         凭据写入入参
     * @return 操作结果
     */
    @SaCheckPermission("ai:provider:credential")
    @Log(title = "AI 供应商凭据", businessType = BusinessType.UPDATE, isSaveRequestData = false, isSaveResponseData = false,
        excludeParamNames = {"apiKey"})
    @PutMapping("/{providerId}/credential")
    public R<Void> saveCredential(@NotNull(message = "供应商ID不能为空") @PathVariable Long providerId,
                                  @Validated @RequestBody AiProviderCredentialBo bo) {
        aiProviderService.saveCredential(providerId, bo.getApiKey());
        return R.ok();
    }

    /**
     * 清空供应商凭据（仅停用状态允许；操作日志不记录请求与响应数据）
     *
     * @param providerId 供应商ID
     * @return 操作结果
     */
    @SaCheckPermission("ai:provider:credential")
    @Log(title = "AI 供应商凭据", businessType = BusinessType.DELETE, isSaveRequestData = false, isSaveResponseData = false,
        excludeParamNames = {"apiKey"})
    @DeleteMapping("/{providerId}/credential")
    public R<Void> clearCredential(@NotNull(message = "供应商ID不能为空") @PathVariable Long providerId) {
        aiProviderService.clearCredential(providerId);
        return R.ok();
    }
}
