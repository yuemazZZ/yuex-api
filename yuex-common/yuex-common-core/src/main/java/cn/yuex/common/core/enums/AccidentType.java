package cn.yuex.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 事故类型（对应字典 biz_accident_type，检修作业安全交底的多选项）
 *
 * @author yuex
 */
@Getter
@AllArgsConstructor
public enum AccidentType {

    /**
     * 物体打击
     */
    OBJECT_STRIKE("1", "物体打击"),

    /**
     * 厂（场）内车辆致害
     */
    SITE_VEHICLE("2", "厂（场）内车辆致害"),

    /**
     * 道路（轨道）车辆致害
     */
    ROAD_VEHICLE("3", "道路（轨道）车辆致害"),

    /**
     * 机械致害
     */
    MACHINE("4", "机械致害"),

    /**
     * 起重致害
     */
    LIFTING("5", "起重致害"),

    /**
     * 触电
     */
    ELECTRIC("6", "触电"),

    /**
     * 淹溺
     */
    DROWNING("7", "淹溺"),

    /**
     * 灼烫
     */
    SCALD("8", "灼烫"),

    /**
     * 火灾
     */
    FIRE("9", "火灾"),

    /**
     * 高处坠落
     */
    HIGH_FALL("10", "高处坠落"),

    /**
     * 跌落
     */
    FALL("11", "跌落"),

    /**
     * 坍塌
     */
    COLLAPSE("12", "坍塌"),

    /**
     * 容器爆炸
     */
    VESSEL_EXPLOSION("13", "容器爆炸"),

    /**
     * 管道爆炸
     */
    PIPELINE_EXPLOSION("14", "管道爆炸"),

    /**
     * 可燃气体爆炸
     */
    COMBUSTIBLE_GAS_EXPLOSION("15", "可燃气体爆炸"),

    /**
     * 可燃液体蒸气爆炸
     */
    COMBUSTIBLE_LIQUID_EXPLOSION("16", "可燃液体蒸气爆炸"),

    /**
     * 粉尘爆炸
     */
    DUST_EXPLOSION("17", "粉尘爆炸"),

    /**
     * 中毒
     */
    POISONING("18", "中毒"),

    /**
     * 窒息
     */
    SUFFOCATION("19", "窒息"),

    /**
     * 泄漏
     */
    LEAKAGE("20", "泄漏"),

    /**
     * 其他事故
     */
    OTHER("21", "其他事故");

    /**
     * 类型编码（字典 biz_accident_type 的 dict_value，改这里必须同步改脚本）
     */
    private final String code;

    /**
     * 类型说明
     */
    private final String info;

}
