package cn.axdxa.biz.ai.agent.controller.admin;

import cn.axdxa.biz.ai.agent.domain.bo.AiAgentCallerAgentBo;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentCallerBo;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentCallerQueryBo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentCallerSecretVo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentCallerVo;
import cn.axdxa.biz.ai.agent.service.IAiAgentCallerService;
import cn.axdxa.common.core.domain.R;
import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import cn.axdxa.common.idempotent.annotation.RepeatSubmit;
import cn.axdxa.common.log.annotation.Log;
import cn.axdxa.common.log.enums.BusinessType;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.dev33.satoken.annotation.SaCheckPermission;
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

/**
 * AI 智能体外部调用方管理端控制器
 *
 * <p>新建 / 重置密钥接口会把明文 appSecret 放进响应返回一次，因此不加 @Log（避免响应体进操作日志）。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/ai/agent/caller")
public class AiAgentCallerController {

    /** 调用方 Service */
    private final IAiAgentCallerService callerService;

    /**
     * 分页查询调用方
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 分页列表（不含密钥）
     */
    @SaCheckPermission("ai:agent:caller:list")
    @GetMapping("/list")
    public TableDataInfo<AiAgentCallerVo> list(AiAgentCallerQueryBo bo, PageQuery pageQuery) {
        return callerService.queryPageList(bo, pageQuery);
    }

    /**
     * 查询调用方详情
     *
     * @param callerId 调用方ID
     * @return 详情
     */
    @SaCheckPermission("ai:agent:caller:query")
    @GetMapping("/{callerId}")
    public R<AiAgentCallerVo> getInfo(@PathVariable Long callerId) {
        return R.ok(callerService.queryById(callerId));
    }

    /**
     * 新建调用方（响应一次性返回 appKey 与 appSecret）
     *
     * @param bo 调用方信息
     * @return 一次性密钥信息
     */
    @SaCheckPermission("ai:agent:caller:add")
    @PostMapping
    public R<AiAgentCallerSecretVo> add(@Validated(AddGroup.class) @RequestBody AiAgentCallerBo bo) {
        return R.ok(callerService.insertByBo(bo));
    }

    /**
     * 修改调用方基础信息（不修改密钥与授权）
     *
     * @param bo 调用方信息
     * @return 操作结果
     */
    @SaCheckPermission("ai:agent:caller:edit")
    @Log(title = "AI 智能体调用方", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody AiAgentCallerBo bo) {
        callerService.updateByBo(bo);
        return R.ok();
    }

    /**
     * 重置签名密钥（响应一次性返回新 appSecret，旧密钥立即失效）
     *
     * @param callerId 调用方ID
     * @return 一次性密钥信息
     */
    @SaCheckPermission("ai:agent:caller:reset")
    @RepeatSubmit()
    @PostMapping("/{callerId}/reset-secret")
    public R<AiAgentCallerSecretVo> resetSecret(@PathVariable Long callerId) {
        return R.ok(callerService.resetSecret(callerId));
    }

    /**
     * 整体替换调用方可调用的智能体授权
     *
     * @param callerId 调用方ID
     * @param bo       智能体ID列表
     * @return 操作结果
     */
    @SaCheckPermission("ai:agent:caller:edit")
    @Log(title = "AI 智能体调用方授权", businessType = BusinessType.GRANT)
    @RepeatSubmit()
    @PutMapping("/{callerId}/agents")
    public R<Void> updateAgents(@PathVariable Long callerId, @RequestBody AiAgentCallerAgentBo bo) {
        AiAgentCallerAgentBo target = bo == null ? new AiAgentCallerAgentBo() : bo;
        target.setCallerId(callerId);
        callerService.updateAgents(target);
        return R.ok();
    }

    /**
     * 删除调用方（已产生调用记录的仅允许停用）
     *
     * @param callerId 调用方ID
     * @return 操作结果
     */
    @SaCheckPermission("ai:agent:caller:remove")
    @Log(title = "AI 智能体调用方", businessType = BusinessType.DELETE)
    @RepeatSubmit()
    @DeleteMapping("/{callerId}")
    public R<Void> remove(@NotNull @PathVariable Long callerId) {
        callerService.deleteById(callerId);
        return R.ok();
    }
}
