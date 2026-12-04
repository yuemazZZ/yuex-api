package cn.yuex.ai.controller.admin;

import cn.yuex.ai.config.AiConfigResolver;
import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.controller.support.AiSseChatDispatcher;
import cn.yuex.ai.domain.bo.AiChatBo;
import cn.yuex.ai.domain.vo.AiChatVo;
import cn.yuex.ai.domain.vo.AiStatusVo;
import cn.yuex.ai.service.IAiChatService;
import cn.yuex.common.core.domain.R;
import cn.yuex.common.ratelimiter.annotation.RateLimiter;
import cn.yuex.common.ratelimiter.enums.LimitType;
import cn.yuex.common.satoken.utils.LoginHelper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.nio.charset.StandardCharsets;

/**
 * AI 对话（管理端）
 *
 * <p>对话接口按「用户自己的数据」设计，不挂 {@code @SaCheckPermission}：只要能登录管理端就能用，
 * 会话本身按 userId 隔离；是否开启由参数 {@code ai.enabled} 控制，未开启时返回明确提示。
 * 知识库维护接口才有权限点（见 {@link AiKnowledgeController}）。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping(AiConstants.ADMIN_API_PREFIX)
public class AiChatController {

    private final IAiChatService chatService;

    private final AiSseChatDispatcher sseChatDispatcher;

    private final AiConfigResolver configResolver;

    /**
     * 非流式问答（一次返回完整回答，适合不支持 SSE 的调用方）
     */
    @RateLimiter(time = 60, count = 20, limitType = LimitType.IP)
    @PostMapping("/chat")
    public R<AiChatVo> chat(@Validated @RequestBody AiChatBo bo) {
        return R.ok(chatService.chat(bo, LoginHelper.getUserId(), LoginHelper.getUserType().getUserType()));
    }

    /**
     * 流式问答（SSE）
     *
     * <p>事件顺序：conversation → reference（可选）→ delta×N → done；异常时发 error。
     * 前端请用 fetch + ReadableStream 读取（POST 场景浏览器 EventSource 不支持）。</p>
     *
     * <p>这里显式把响应 Content-Type 改成 {@code text/event-stream}：登录拦截器在 preHandle
     * 里会把响应头预设成 application/json，异步 SSE 若不覆盖，浏览器/前端会按 JSON 解析导致流式失效。</p>
     */
    @RateLimiter(time = 60, count = 20, limitType = LimitType.IP)
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@Validated @RequestBody AiChatBo bo, HttpServletResponse response) {
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        return sseChatDispatcher.dispatch(bo);
    }

    /**
     * 查询 AI 功能状态（前端据此决定是否展示 AI 入口、提示未配置密钥）
     */
    @GetMapping("/status")
    public R<AiStatusVo> status() {
        return R.ok(configResolver.status());
    }

}
