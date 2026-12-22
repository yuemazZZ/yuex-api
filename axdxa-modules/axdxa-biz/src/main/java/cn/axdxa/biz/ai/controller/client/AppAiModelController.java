package cn.axdxa.biz.ai.controller.client;

import cn.axdxa.biz.ai.domain.vo.AiModelOptionVo;
import cn.axdxa.biz.ai.service.IAiModelSceneService;
import cn.axdxa.common.core.domain.R;
import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AI 模型选项用户端控制器
 *
 * <p>用户端接口路径为管理端路径增加 /client 前缀；由于 /client/** 被主拦截器排除，必须显式加 @SaCheckLogin。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/client/ai/model")
public class AppAiModelController {

    /**
     * AI 模型场景配置业务服务
     */
    private final IAiModelSceneService aiModelSceneService;

    /**
     * 查询当前用户可选的对话模型选项（固定 client_chat 场景，不接收 scene 参数）
     *
     * @return 可用模型选项列表（白名单字段，不含 ID、供应商、上游模型、地址与凭据）；无可用模型时返回空数组
     */
    @SaCheckLogin
    @GetMapping("/options")
    public R<List<AiModelOptionVo>> options() {
        return R.ok(aiModelSceneService.listClientOptions());
    }
}
