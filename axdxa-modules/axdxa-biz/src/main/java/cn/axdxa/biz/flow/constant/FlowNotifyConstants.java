package cn.axdxa.biz.flow.constant;

/**
 * 流程消息通知常量（站内信的站内跳转地址）
 *
 * <p>{@code pcUrl} 取值与前端 PC 路由、{@code sys_menu} 菜单 path、{@code sys_quick_entry} 登记路径保持一致。</p>
 *
 * @author axdxa
 */
public interface FlowNotifyConstants {

    /** 流程待办页（通知审批人查看新任务）— PC */
    String FLOW_TODO_URL = "/flow/flowTodo";

    /** 我的发起页（通知发起人查看审批结果）— PC */
    String FLOW_INITIATED_URL = "/flow/flowInitiated";

}
