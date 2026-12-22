package cn.axdxa.biz.ai.controller.admin;

import cn.axdxa.biz.ai.domain.bo.AiModelBo;
import cn.axdxa.biz.ai.domain.bo.AiModelSceneBo;
import cn.axdxa.biz.ai.domain.bo.AiModelStatusBo;
import cn.axdxa.biz.ai.domain.vo.AiModelSceneVo;
import cn.axdxa.biz.ai.domain.vo.AiModelVo;
import cn.axdxa.biz.ai.service.IAiModelSceneService;
import cn.axdxa.biz.ai.service.IAiModelService;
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
 * AI 模型定义与场景配置管理端控制器
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/ai/model")
public class AiModelController extends BaseController {

    /**
     * AI 模型业务服务
     */
    private final IAiModelService aiModelService;

    /**
     * AI 模型场景配置业务服务
     */
    private final IAiModelSceneService aiModelSceneService;

    /**
     * 查询模型列表
     *
     * @param bo        查询条件（modelName/modelCode 模糊，providerId/modelType/status 精确）
     * @param pageQuery 分页参数
     * @return 模型分页列表（含供应商名称/状态，不含凭据）
     */
    @SaCheckPermission("ai:model:list")
    @GetMapping("/list")
    public TableDataInfo<AiModelVo> list(AiModelBo bo, PageQuery pageQuery) {
        return aiModelService.queryPageList(bo, pageQuery);
    }

    /**
     * 获取模型详情
     *
     * @param modelId 模型ID
     * @return 模型详情（含供应商名称/状态，不含凭据）
     */
    @SaCheckPermission("ai:model:query")
    @GetMapping("/{modelId}")
    public R<AiModelVo> getInfo(@NotNull(message = "模型ID不能为空") @PathVariable Long modelId) {
        return R.ok(aiModelService.queryById(modelId));
    }

    /**
     * 新增模型定义
     *
     * @param bo 模型定义
     * @return 新增的模型ID
     */
    @SaCheckPermission("ai:model:add")
    @Log(title = "AI 模型", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Long> add(@Validated(AddGroup.class) @RequestBody AiModelBo bo) {
        return R.ok(aiModelService.insertByBo(bo));
    }

    /**
     * 修改模型定义（modelCode 不可修改；status 为空保留原值）
     *
     * @param bo 模型定义（含 modelId）
     * @return 操作结果
     */
    @SaCheckPermission("ai:model:edit")
    @Log(title = "AI 模型", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody AiModelBo bo) {
        aiModelService.updateByBo(bo);
        return R.ok();
    }

    /**
     * 启用/停用模型
     *
     * @param bo 模型ID与目标状态
     * @return 操作结果
     */
    @SaCheckPermission("ai:model:edit")
    @Log(title = "AI 模型", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping("/changeStatus")
    public R<Void> changeStatus(@Validated @RequestBody AiModelStatusBo bo) {
        aiModelService.changeStatus(bo);
        return R.ok();
    }

    /**
     * 删除模型（单个或逗号分隔多个）
     *
     * @param modelIds 模型ID数组
     * @return 操作结果
     */
    @SaCheckPermission("ai:model:remove")
    @Log(title = "AI 模型", businessType = BusinessType.DELETE)
    @RepeatSubmit()
    @DeleteMapping("/{modelIds}")
    public R<Void> remove(@NotEmpty(message = "模型ID不能为空") @PathVariable Long[] modelIds) {
        aiModelService.deleteByIds(List.of(modelIds));
        return R.ok();
    }

    /**
     * 查询指定场景的模型配置（已挂载项、默认项与可新增候选模型）
     *
     * @param sceneCode 场景编码（由 AiSceneCode 枚举定义）
     * @return 场景配置视图
     */
    @SaCheckPermission("ai:model:edit")
    @GetMapping("/scene/{sceneCode}")
    public R<AiModelSceneVo> getSceneConfig(@PathVariable String sceneCode) {
        return R.ok(aiModelSceneService.getSceneConfig(sceneCode));
    }

    /**
     * 保存指定场景的模型配置（整体替换该场景的挂载关系与默认模型）
     *
     * @param sceneCode 场景编码（由 AiSceneCode 枚举定义）
     * @param bo        默认模型ID与挂载模型ID列表（数组顺序即展示顺序）
     * @return 操作结果
     */
    @SaCheckPermission("ai:model:edit")
    @Log(title = "AI 模型场景配置", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping("/scene/{sceneCode}")
    public R<Void> saveSceneConfig(@PathVariable String sceneCode, @RequestBody AiModelSceneBo bo) {
        aiModelSceneService.saveSceneConfig(sceneCode, bo);
        return R.ok();
    }
}
