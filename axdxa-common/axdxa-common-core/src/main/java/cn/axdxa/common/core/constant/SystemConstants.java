package cn.axdxa.common.core.constant;

/**
 * 系统常量信息
 *
 * @author Lion Li
 */
public interface SystemConstants {

    /**
     * 正常状态
     */
    String NORMAL = "0";

    /**
     * 异常状态
     */
    String DISABLE = "1";

    /**
     * 是否为系统默认（是）
     */
    String YES = "Y";

    /**
     * 是否为系统默认（否）
     */
    String NO = "N";

    /**
     * 是否菜单外链（是）
     */
    String YES_FRAME = "0";

    /**
     * 是否菜单外链（否）
     */
    String NO_FRAME = "1";

    /**
     * 菜单类型（目录）
     */
    String TYPE_DIR = "M";

    /**
     * 菜单类型（菜单）
     */
    String TYPE_MENU = "C";

    /**
     * 菜单类型（按钮）
     */
    String TYPE_BUTTON = "F";

    /**
     * Layout组件标识
     */
    String LAYOUT = "Layout";

    /**
     * ParentView组件标识
     */
    String PARENT_VIEW = "ParentView";

    /**
     * InnerLink组件标识
     */
    String INNER_LINK = "InnerLink";

    /**
     * 超级管理员角色 roleKey（权限判定的唯一依据：持有该角色即视为超级管理员）
     */
    String SUPER_ADMIN_ROLE_KEY = "superadmin";

    /**
     * 管理员角色 roleKey（初始化脚本种子角色，持有者拥有全部菜单权限）
     */
    String ADMIN_ROLE_KEY = "admin";

    /**
     * 散户默认角色 roleKey（用户端注册时自动授予，不分配菜单）
     */
    String APP_USER_ROLE_KEY = "app_user";

    /**
     * 超级管理员账号 ID（仅初始化脚本约定与无登录态兜底使用，禁止用于权限判定；权限判定统一按 {@link #SUPER_ADMIN_ROLE_KEY}）
     */
    Long SUPER_ADMIN_ID = 1L;

    /**
     * 根部门祖级列表
     */
    String ROOT_DEPT_ANCESTORS = "0";

    /**
     * 默认部门 ID
     */
    Long DEFAULT_DEPT_ID = 100L;

    /**
     * 用户初始密码参数键（sys_config.config_key）
     */
    String CONFIG_KEY_INIT_PASSWORD = "sys.user.initPassword";

    /**
     * 初始密码强制修改开关参数键（sys_config.config_key，true 开启 / false 关闭）
     */
    String CONFIG_KEY_FORCE_CHANGE_INIT_PASSWORD = "sys.user.forceChangeInitPwd";

    /**
     * 排除敏感属性字段（用于操作日志与全局请求日志脱敏；apiKey 覆盖 AI 模型供应商凭据写入请求）
     */
    String[] EXCLUDE_PROPERTIES = { "password", "oldPassword", "newPassword", "confirmPassword", "apiKey" };


}
