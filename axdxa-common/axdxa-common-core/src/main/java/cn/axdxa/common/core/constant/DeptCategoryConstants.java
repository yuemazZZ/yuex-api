package cn.axdxa.common.core.constant;

/**
 * 部门类别编码（sys_dept.dept_category）
 *
 * <p>部门管理页按这些英文值维护；不属于以下几类的值按「无类别」处理。层级由高到低一般为
 * 公司 → 部门 / 中心 / 工厂（三者平级）→ 车间 / 工段（可有可无）→ 装置 / 单元 → 班组。</p>
 *
 * @author axdxa
 */
public interface DeptCategoryConstants {

    /**
     * 公司（顶级）
     */
    String COMPANY = "company";

    /**
     * 部门（与中心、工厂平级）
     */
    String DEPARTMENT = "department";

    /**
     * 中心（与部门、工厂平级）
     */
    String CENTER = "center";

    /**
     * 工厂（与部门、中心平级）
     */
    String FACTORY = "factory";

    /**
     * 车间 / 工段（可有可无；车间及以下的装置 / 单元、班组都向上归到它）
     */
    String WORKSHOP = "workshop";

    /**
     * 装置 / 单元（车间 / 工段之下、班组之上）
     */
    String UNIT = "unit";

    /**
     * 班组
     */
    String TEAM = "team";

}
