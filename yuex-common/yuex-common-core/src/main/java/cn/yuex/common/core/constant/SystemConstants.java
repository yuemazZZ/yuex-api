package cn.yuex.common.core.constant;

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
     * 超级管理员角色 roleKey
     */
    String SUPER_ADMIN_ROLE_KEY = "superadmin";

    /**
     * 管理员角色 roleKey
     */
    String ADMIN_ROLE_KEY = "admin";

    /**
     * 承包商人员角色 roleKey（负责人 / 人员开通承包商账号时的默认角色）
     */
    String CONTRACTOR_ROLE_KEY = "contractor";

    /**
     * 工程师角色 roleKey（检修作业审批：一般检修作业的使用单位 / 管理单位审批人候选）
     */
    String ENGINEER_ROLE_KEY = "engineer";

    /**
     * 经理角色 roleKey（检修作业审批：重要检修作业的使用单位 / 管理单位审批人候选）
     */
    String MANAGER_ROLE_KEY = "manager";

    /**
     * 副经理角色 roleKey（检修作业审批：重要检修作业的使用单位 / 管理单位审批人候选）
     */
    String DEPUTY_MANAGER_ROLE_KEY = "deputyManager";

    /**
     * 总经理角色 roleKey
     */
    String GENERAL_MANAGER_ROLE_KEY = "generalManager";

    /**
     * 副总经理角色 roleKey
     */
    String DEPUTY_GENERAL_MANAGER_ROLE_KEY = "deputyGeneralManager";

    /**
     * 总监角色 roleKey
     */
    String DIRECTOR_ROLE_KEY = "director";

    /**
     * 副总监角色 roleKey
     */
    String DEPUTY_DIRECTOR_ROLE_KEY = "deputyDirector";

    /**
     * 班长角色 roleKey（检修作业：当班班长指派监护人）
     */
    String MONITOR_ROLE_KEY = "monitor";

    /**
     * 主管角色 roleKey
     */
    String SUPERVISOR_ROLE_KEY = "supervisor";

    /**
     * 超级管理员ID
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
     * 排除敏感属性字段
     */
    String[] EXCLUDE_PROPERTIES = { "password", "oldPassword", "newPassword", "confirmPassword" };


}
