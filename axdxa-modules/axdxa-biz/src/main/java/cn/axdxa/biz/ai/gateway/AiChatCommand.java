package cn.axdxa.biz.ai.gateway;

import cn.axdxa.biz.ai.domain.dto.AiResolvedModel;
import lombok.Builder;
import lombok.Data;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.tool.ToolCallback;

import java.math.BigDecimal;
import java.util.List;

/**
 * 一次模型对话调用的内部命令
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
public class AiChatCommand {

    /** 已解析并校验可用的模型 */
    private AiResolvedModel model;

    /** 系统提示词（可为空，不替换变量） */
    private String systemPrompt;

    /** 用户消息（已渲染变量） */
    private String userPrompt;

    /** 温度（NULL 用模型默认值） */
    private BigDecimal temperature;

    /** top_p（NULL 用模型默认值） */
    private BigDecimal topP;

    /** 最大输出 token（NULL 用模型默认值） */
    private Integer maxTokens;

    /** 是否要求模型以 JSON 对象返回（json_object 响应格式） */
    private boolean jsonObject;

    /** 会话历史（活动视图消息，按时间顺序；插入在 system 与本次 user 消息之间） */
    private List<Message> history;

    /** 本次可用的工具回调（长期记忆工具等；空表示不使用工具） */
    private List<ToolCallback> toolCallbacks;
}
