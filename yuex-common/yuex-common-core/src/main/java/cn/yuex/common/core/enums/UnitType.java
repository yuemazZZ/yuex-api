package cn.yuex.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 单位类型（对应字典 biz_unit_type）
 *
 * @author yuex
 */
@Getter
@AllArgsConstructor
public enum UnitType {

    /**
     * 内部
     */
    INTERNAL("internal", "内部"),

    /**
     * 承包商
     */
    CONTRACTOR("contractor", "承包商");

    /**
     * 类型编码（字典 biz_unit_type 的 dict_value，改这里必须同步改脚本）
     */
    private final String code;

    /**
     * 类型说明
     */
    private final String info;

}
