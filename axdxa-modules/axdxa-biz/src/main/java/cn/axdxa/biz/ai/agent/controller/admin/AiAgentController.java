package cn.axdxa.biz.ai.agent.controller.admin;

import cn.axdxa.biz.ai.agent.domain.bo.AiAgentBo;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentDebugBo;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentPublishBo;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentStatusBo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentDebugVo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentVersionVo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentVo;
import cn.axdxa.biz.ai.agent.service.IAiAgentRuntime;
import cn.axdxa.biz.ai.agent.service.IAiAgentService;
import cn.axdxa.biz.ai.agent.open.AgentOpenStreamSupport;
import cn.axdxa.common.core.domain.R;
import cn.axdxa.common.core.service.ai.AiAgentInvokeException;
import cn.axdxa.common.core.service.ai.AiAgentInvokeResult;
import cn.axdxa.common.core.service.ai.AiAgentStreamEvent;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.idempotent.annotation.RepeatSubmit;
import cn.axdxa.common.log.annotation.Log;
import cn.axdxa.common.log.enums.BusinessType;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.web.core.BaseController;
import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * AI 智能体管理端控制器（定义、草稿、发布、版本、调试）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/ai/agent")
public class AiAgentController extends BaseController {

    /** 智能体管理 Service */
    private final IAiAgentService agentService;

    /** 智能体运行时（管理端调试用） */
    private final IAiAgentRuntime runtime;

    /**
     * 分页查询智能体列表
     *
     * @param agentName 名称（模糊）
     * @param agentCode 编码（模糊）
     * @param status    状态（0启用 1停用）
     * @param pageQuery 分页参数
     * @return 分页列表
     */
    @SaCheckPermission("ai:agent:list")
    @GetMapping("/list")
    public TableDataInfo<AiAgentVo> list(@RequestParam(required = false) String agentName,
                                         @RequestParam(required = false) String agentCode,
                                         @RequestParam(required = false) String status,
                                         PageQuery pageQuery) {
        return agentService.queryPageList(agentName, agentCode, status, pageQuery);
    }

    /**
     * 查询智能体详情（含草稿配置）
     *
     * @param agentId 智能体ID
     * @return 详情
     */
    @SaCheckPermission("ai:agent:query")
    @GetMapping("/{agentId}")
    public R<AiAgentVo> getInfo(@NotNull(message = "智能体ID不能为空") @PathVariable Long agentId) {
        return R.ok(agentService.queryById(agentId));
    }

    /**
     * 新建智能体（同时创建 v1 草稿）
     *
     * @param bo 智能体与配置
     * @return 新智能体ID
     */
    @SaCheckPermission("ai:agent:add")
    @Log(title = "AI 智能体", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Long> add(@Validated(AddGroup.class) @RequestBody AiAgentBo bo) {
        return R.ok(agentService.insertByBo(bo));
    }

    /**
     * 保存基本信息与草稿配置（已发布则自动生成新草稿）
     *
     * @param bo 智能体与配置
     * @return 操作结果
     */
    @SaCheckPermission("ai:agent:edit")
    @Log(title = "AI 智能体", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody AiAgentBo bo) {
        agentService.updateByBo(bo);
        return R.ok();
    }

    /**
     * 删除智能体（仅从未发布过的草稿可删）
     *
     * @param agentId 智能体ID
     * @return 操作结果
     */
    @SaCheckPermission("ai:agent:remove")
    @Log(title = "AI 智能体", businessType = BusinessType.DELETE)
    @RepeatSubmit()
    @DeleteMapping("/{agentId}")
    public R<Void> remove(@NotNull(message = "智能体ID不能为空") @PathVariable Long agentId) {
        agentService.deleteById(agentId);
        return R.ok();
    }

    /**
     * 发布当前草稿
     *
     * @param agentId 智能体ID
     * @param bo      发布入参（变更说明）
     * @return 操作结果
     */
    @SaCheckPermission("ai:agent:publish")
    @Log(title = "AI 智能体发布", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PostMapping("/{agentId}/publish")
    public R<Void> publish(@NotNull(message = "智能体ID不能为空") @PathVariable Long agentId,
                           @Validated @RequestBody(required = false) AiAgentPublishBo bo) {
        agentService.publish(agentId, bo == null ? null : bo.getChangeLog());
        return R.ok();
    }

    /**
     * 启用 / 停用智能体
     *
     * @param bo 智能体ID与目标状态
     * @return 操作结果
     */
    @SaCheckPermission("ai:agent:edit")
    @Log(title = "AI 智能体", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping("/changeStatus")
    public R<Void> changeStatus(@Validated @RequestBody AiAgentStatusBo bo) {
        agentService.changeStatus(bo);
        return R.ok();
    }

    /**
     * 管理端调试当前草稿（不改变发布指针；请求体含业务数据，故不加 @Log）
     *
     * @param agentId 智能体ID
     * @param bo      变量与可选模型
     * @return 调试结果（失败也以 200 返回 success=false 与 errorCode）
     */
    @SaCheckPermission("ai:agent:debug")
    @PostMapping("/{agentId}/debug")
    public R<AiAgentDebugVo> debug(@NotNull(message = "智能体ID不能为空") @PathVariable Long agentId,
                                   @RequestBody(required = false) AiAgentDebugBo bo) {
        AiAgentDebugBo debug = bo == null ? new AiAgentDebugBo() : bo;
        try {
            AiAgentInvokeResult result = runtime.debugDraft(agentId, debug.getVariables(), debug.getRequestedModelCode(), debug.getSessionKey());
            return R.ok(AiAgentDebugVo.builder()
                .success(true)
                .runId(result.getRunId())
                .text(result.getText())
                .data(result.getData())
                .modelCode(result.getModelCode())
                .usage(result.getUsage())
                .durationMs(result.getDurationMs())
                .finishReason(result.getFinishReason())
                .versionNo(result.getVersionNo())
                .build());
        } catch (AiAgentInvokeException e) {
            return R.ok(AiAgentDebugVo.builder()
                .success(false)
                .runId(e.getRunId())
                .errorCode(e.getErrorCode().name())
                .message(e.getMessage())
                .build());
        }
    }

    /**
     * 管理端调试当前草稿（SSE 流式；事件依次为 delta* → done / error）
     *
     * @param agentId 智能体ID
     * @param bo      变量与可选模型
     * @return SSE 事件流
     */
    @SaCheckPermission("ai:agent:debug")
    @PostMapping(value = "/{agentId}/debug/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter debugStream(@NotNull(message = "智能体ID不能为空") @PathVariable Long agentId,
                                  @RequestBody(required = false) AiAgentDebugBo bo) {
        AiAgentDebugBo debug = bo == null ? new AiAgentDebugBo() : bo;
        SseEmitter emitter = new SseEmitter(AgentOpenStreamSupport.STREAM_TIMEOUT_MS);
        AgentOpenStreamSupport.pump(runtime.debugDraftStream(agentId, debug.getVariables(), debug.getRequestedModelCode(), debug.getSessionKey()), emitter, event -> {
            Map<String, Object> payload = new java.util.LinkedHashMap<>();
            payload.put("type", event.getType());
            payload.put("text", event.getText());
            payload.put("result", event.getResult());
            payload.put("errorCode", event.getErrorCode());
            payload.put("message", event.getMessage());
            payload.put("runId", event.getRunId());
            return payload;
        });
        return emitter;
    }

    /**
     * 查询版本列表（不含配置正文）
     *
     * @param agentId 智能体ID
     * @return 版本列表
     */
    @SaCheckPermission("ai:agent:query")
    @GetMapping("/{agentId}/versions")
    public R<List<AiAgentVersionVo>> listVersions(@NotNull(message = "智能体ID不能为空") @PathVariable Long agentId) {
        return R.ok(agentService.listVersions(agentId));
    }

    /**
     * 查询某版本详情（含配置）
     *
     * @param versionId 版本ID
     * @return 版本详情
     */
    @SaCheckPermission("ai:agent:query")
    @GetMapping("/version/{versionId}")
    public R<AiAgentVersionVo> getVersion(@NotNull(message = "版本ID不能为空") @PathVariable Long versionId) {
        return R.ok(agentService.getVersion(versionId));
    }

    /**
     * 以历史版本为底新建草稿（回滚的前半步）
     *
     * @param agentId   智能体ID
     * @param versionId 来源版本ID
     * @return 新草稿版本ID
     */
    @SaCheckPermission("ai:agent:edit")
    @Log(title = "AI 智能体回滚草稿", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PostMapping("/{agentId}/versions/from/{versionId}")
    public R<Long> createDraftFromVersion(@PathVariable Long agentId, @PathVariable Long versionId) {
        return R.ok(agentService.createDraftFromVersion(agentId, versionId));
    }
}
