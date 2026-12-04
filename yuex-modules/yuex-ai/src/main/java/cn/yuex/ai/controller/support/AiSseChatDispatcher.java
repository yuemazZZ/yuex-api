package cn.yuex.ai.controller.support;

import cn.yuex.ai.client.StreamAbortedException;
import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.domain.bo.AiChatBo;
import cn.yuex.ai.domain.vo.AiChatVo;
import cn.yuex.ai.service.IAiChatService;
import cn.yuex.common.core.enums.UserType;
import cn.yuex.common.satoken.utils.LoginHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * AI 流式对话分发器
 *
 * <p>流式对话必须异步执行：模型可能输出几十秒，不能占着 Web 请求线程。
 * 这里负责三件事：解析当前登录人（异步线程拿不到 Sa-Token 上下文，必须在请求线程里先取好）、
 * 创建 SSE 连接、把对话任务提交到 AI 专用线程池。</p>
 *
 * <p>管理端与用户端 Controller 共用本类，避免两份重复的流式编排代码。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiSseChatDispatcher {

    private final IAiChatService chatService;

    private final ThreadPoolExecutor aiChatExecutor;

    /**
     * 分发一次流式对话
     *
     * @param bo 对话请求
     * @return SSE 连接（立即返回，内容后续推送）
     */
    public SseEmitter dispatch(AiChatBo bo) {
        // 登录态只在请求线程有效，先取出来再进线程池
        Long userId = LoginHelper.getUserId();
        String userType = resolveCurrentUserType();
        SseEmitter emitter = new SseEmitter(AiConstants.SSE_TIMEOUT_MILLIS);
        AiSseChatListener listener = new AiSseChatListener(emitter);
        emitter.onTimeout(listener::close);
        emitter.onError(error -> listener.close());
        emitter.onCompletion(listener::close);
        try {
            aiChatExecutor.execute(() -> {
                try {
                    AiChatVo result = chatService.streamChat(bo, userId, userType, listener);
                    if (!listener.isClosed()) {
                        listener.onDone(result);
                    }
                } catch (StreamAbortedException e) {
                    // 前端主动断开属于正常结束，不按错误记日志
                    log.info("AI 流式对话中断：{}", e.getMessage());
                } catch (Exception e) {
                    log.error("AI 流式对话失败，userId={}", userId, e);
                    listener.onError(e.getMessage());
                } finally {
                    listener.close();
                }
            });
        } catch (RejectedExecutionException e) {
            // 并发流已到池上限：不能回退到请求线程执行（会让 SSE 退化成同步阻塞），
            // 直接推 error 事件（SseEmitter 会缓冲，返回后由 MVC 补发）并结束连接
            log.warn("AI 对话线程池已满，拒绝本次流式请求，userId={}", userId);
            listener.onError("AI 助手当前使用人数较多，请稍后再试");
            listener.close();
        }
        return emitter;
    }

    /**
     * 解析当前用户类型（异常时按管理端用户处理，仅影响会话 user_type 标记）
     *
     * @return 用户类型
     */
    private String resolveCurrentUserType() {
        try {
            return LoginHelper.getUserType().getUserType();
        } catch (Exception e) {
            return UserType.SYS_USER.getUserType();
        }
    }

}
