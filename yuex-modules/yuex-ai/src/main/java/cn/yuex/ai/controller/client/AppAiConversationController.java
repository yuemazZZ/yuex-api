package cn.yuex.ai.controller.client;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.domain.bo.AiConversationBo;
import cn.yuex.ai.domain.vo.AiConversationVo;
import cn.yuex.ai.domain.vo.AiMessageVo;
import cn.yuex.ai.service.IAiConversationService;
import cn.yuex.common.core.domain.R;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import cn.yuex.common.satoken.utils.LoginHelper;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AI 会话记录（用户端 / App）
 *
 * @author yuex
 * @date 2026-12-04
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping(AiConstants.CLIENT_API_PREFIX + "/conversation")
public class AppAiConversationController {

    private final IAiConversationService conversationService;

    /**
     * 查询当前登录人的会话列表
     */
    @SaCheckLogin
    @GetMapping("/list")
    public TableDataInfo<AiConversationVo> list(AiConversationBo bo, PageQuery pageQuery) {
        return conversationService.queryMyPageList(LoginHelper.getUserId(), bo, pageQuery);
    }

    /**
     * 查询某个会话的消息记录
     *
     * @param conversationId 会话ID
     * @param limit          最多返回条数（默认 100，最大 200）
     */
    @SaCheckLogin
    @GetMapping("/{conversationId}/messages")
    public R<List<AiMessageVo>> messages(@PathVariable Long conversationId,
                                         @RequestParam(value = "limit", required = false,
                                             defaultValue = "" + AiConstants.MESSAGE_QUERY_DEFAULT) Integer limit) {
        return R.ok(conversationService.queryMessages(conversationId, LoginHelper.getUserId(), limit));
    }

    /**
     * 删除当前登录人的会话
     *
     * @param conversationIds 会话ID串
     */
    @SaCheckLogin
    @DeleteMapping("/{conversationIds}")
    public R<Void> remove(@NotEmpty(message = "会话ID不能为空")
                          @PathVariable Long[] conversationIds) {
        conversationService.deleteMyConversations(LoginHelper.getUserId(), List.of(conversationIds));
        return R.ok();
    }

}
