package cn.yuex.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 业务类型
 *
 * @author yuex
 */
@Getter
@AllArgsConstructor
public enum BizBusinessType {

    /**
     * 承包商管理
     */
    CONTRACTOR("1", "承包商管理"),

    /**
     * 隐患排查
     */
    HAZARD("2", "隐患排查"),

    /**
     * 作业安全
     */
    WORK_SAFETY("3", "作业安全");

    /**
     * 类型编码
     */
    private final String code;

    /**
     * 类型说明
     */
    private final String info;

}
