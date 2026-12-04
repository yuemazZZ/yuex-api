package cn.yuex.ai.controller.client;

import cn.dev33.satoken.annotation.SaCheckLogin;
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
 * AI 对话（用户端 / App）
 *
 * <p>{@code /client/**} 已从管理端登录拦截器排除，这里显式加 {@link SaCheckLogin}：
 * 散户（app_user）与企业用户（sys_user）都可用，会话按 userId 隔离。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping(AiConstants.CLIENT_API_PREFIX)
public class AppAiChatController {

    private final IAiChatService chatService;

    private final AiSseChatDispatcher sseChatDispatcher;

    private final AiConfigResolver configResolver;

    /**
     * 非流式问答
     */
    @SaCheckLogin
    @RateLimiter(time = 60, count = 20, limitType = LimitType.IP)
    @PostMapping("/chat")
    public R<AiChatVo> chat(@Validated @RequestBody AiChatBo bo) {
        return R.ok(chatService.chat(bo, LoginHelper.getUserId(), LoginHelper.getUserType().getUserType()));
    }

    /**
     * 流式问答（SSE）
     *
     * <p>显式覆盖响应 Content-Type：拦截器会把它预设成 application/json，
     * 不覆盖会导致浏览器/前端按 JSON 解析、流式失效。</p>
     */
    @SaCheckLogin
    @RateLimiter(time = 60, count = 20, limitType = LimitType.IP)
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@Validated @RequestBody AiChatBo bo, HttpServletResponse response) {
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        return sseChatDispatcher.dispatch(bo);
    }

    /**
     * 查询 AI 功能状态
     */
    @SaCheckLogin
    @GetMapping("/status")
    public R<AiStatusVo> status() {
        return R.ok(configResolver.status());
    }

}
