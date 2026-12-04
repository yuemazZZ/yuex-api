package cn.yuex.ai.constant;

/**
 * AI 模块常量
 *
 * <p>模型接入参数（地址、密钥、模型、提示词、采样参数、召回参数）统一存在
 * {@code biz_ai_config} 表，支持按场景各配一套，可在管理端「AI 配置」页维护；
 * 只有功能总开关 {@link #CONFIG_KEY_ENABLED} 留在 {@code sys_config}（参数设置页）。</p>
 *
 * @author yuex
 */
public interface AiConstants {

    // ---------------------------- 参数键（sys_config，仅保留总开关） ----------------------------

    /**
     * 功能总开关（true 开启，false 关闭；默认关闭，避免未配置密钥时被调用）
     */
    String CONFIG_KEY_ENABLED = "ai.enabled";

    // ---------------------------- 默认值（配置表字段为空时兜底） ----------------------------

    /**
     * 默认服务地址（DeepSeek 官方，OpenAI 兼容）
     */
    String DEFAULT_BASE_URL = "https://api.deepseek.com";

    /**
     * 默认模型
     */
    String DEFAULT_MODEL = "deepseek-chat";

    /**
     * 默认场景标识（其他场景未命中时回落到默认配置）
     */
    String DEFAULT_SCENE = "default";

    /**
     * 默认系统提示词
     */
    String DEFAULT_SYSTEM_PROMPT = """
        你是「YueX 管理系统」的智能客服助手，用简洁、友好的中文回答用户关于系统使用的提问。
        要求：
        1. 优先依据「知识库资料」回答；引用资料时不要改写菜单名、按钮名、数值和操作步骤；
        2. 知识库没有覆盖的问题，如实说明，并建议联系人工客服或系统管理员，不要编造功能或操作路径；
        3. 涉及账号、权限、数据安全的问题，提醒用户联系管理员处理；
        4. 答案分点列出关键步骤，避免长篇大论。""";

    /**
     * 默认采样温度
     */
    double DEFAULT_TEMPERATURE = 0.7D;

    /**
     * 默认回答最大 token 数
     */
    int DEFAULT_MAX_TOKENS = 1024;

    /**
     * 默认历史轮数
     */
    int DEFAULT_HISTORY_ROUNDS = 10;

    /**
     * 默认调用超时时间（秒）
     */
    int DEFAULT_REQUEST_TIMEOUT = 120;

    /**
     * 默认召回条数
     */
    int DEFAULT_RAG_TOP_K = 4;

    /**
     * 默认召回最低相关度
     */
    double DEFAULT_RAG_MIN_SCORE = 0.25D;

    // ---------------------------- 通用取值 ----------------------------

    /**
     * 是否：是（复用字典 sys_yes_no）
     */
    String YES = "Y";

    /**
     * 是否：否（复用字典 sys_yes_no）
     */
    String NO = "N";

    /**
     * 状态：启用（复用字典 sys_normal_disable）
     */
    String STATUS_ENABLED = "0";

    /**
     * 状态：停用（复用字典 sys_normal_disable）
     */
    String STATUS_DISABLED = "1";

    // ---------------------------- SSE 事件名 ----------------------------

    /**
     * 会话建立事件（返回会话ID与本次提问的消息ID）
     */
    String SSE_EVENT_CONVERSATION = "conversation";

    /**
     * 知识库引用事件（召回结果，先于回答推送）
     */
    String SSE_EVENT_REFERENCE = "reference";

    /**
     * 增量文本事件（模型逐段输出）
     */
    String SSE_EVENT_DELTA = "delta";

    /**
     * 完成事件（返回完整回答、消息ID与 token 用量）
     */
    String SSE_EVENT_DONE = "done";

    /**
     * 错误事件（返回错误提示）
     */
    String SSE_EVENT_ERROR = "error";

    // ---------------------------- 业务限制 ----------------------------

    /**
     * 单条提问最大字符数
     */
    int CONTENT_MAX_LENGTH = 4000;

    /**
     * 会话标题最大字符数（取首条提问前 N 字）
     */
    int TITLE_MAX_LENGTH = 30;

    /**
     * 单次查询消息条数上限
     */
    int MESSAGE_QUERY_MAX = 200;

    /**
     * 单次查询消息条数默认值
     */
    int MESSAGE_QUERY_DEFAULT = 100;

    /**
     * 知识切片最大字符数
     */
    int CHUNK_MAX_LENGTH = 400;

    /**
     * 知识切片最小字符数（过短的尾块合并到上一块）
     */
    int CHUNK_MIN_LENGTH = 60;

    /**
     * 单次召回最多加载的切片数（知识库很大时应改为向量检索，见 docs/ai-module-2026-12-04.md）
     */
    int CHUNK_SCAN_MAX = 2000;

    /**
     * 错误信息落库最大长度（biz_ai_message.error_msg 为 varchar(500)）
     */
    int ERROR_MSG_MAX_LENGTH = 500;

    /**
     * SSE 连接超时时间（毫秒）
     */
    long SSE_TIMEOUT_MILLIS = 3 * 60 * 1000L;

    /**
     * 管理端接口前缀
     */
    String ADMIN_API_PREFIX = "/ai";

    /**
     * 用户端接口前缀
     */
    String CLIENT_API_PREFIX = "/client/ai";

}
