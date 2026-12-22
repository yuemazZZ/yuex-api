package cn.axdxa.biz.ai.agent.controller.admin;

import cn.axdxa.biz.ai.agent.domain.bo.AiAgentRunQueryBo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentRunVo;
import cn.axdxa.biz.ai.agent.service.IAiAgentRunService;
import cn.axdxa.common.core.domain.R;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 智能体运行记录管理端控制器
 *
 * @author axdxa
 * @date 2026-12-22
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/ai/agent/run")
public class AiAgentRunController {

    /** 运行记录 Service */
    private final IAiAgentRunService runService;

    /**
     * 分页查询运行记录（不返回输入输出内容）
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 分页列表
     */
    @SaCheckPermission("ai:agent:list")
    @GetMapping("/list")
    public TableDataInfo<AiAgentRunVo> list(AiAgentRunQueryBo bo, PageQuery pageQuery) {
        return runService.queryPageList(bo, pageQuery);
    }

    /**
     * 查询运行记录详情（调试内容需额外权限 ai:agent:run:content，且只对 ADMIN_DEBUG 记录返回）
     *
     * @param runId 运行记录ID
     * @return 详情
     */
    @SaCheckPermission("ai:agent:query")
    @GetMapping("/{runId}")
    public R<AiAgentRunVo> getInfo(@PathVariable Long runId) {
        boolean includeContent = StpUtil.hasPermission("ai:agent:run:content");
        return R.ok(runService.queryById(runId, includeContent));
    }
}
