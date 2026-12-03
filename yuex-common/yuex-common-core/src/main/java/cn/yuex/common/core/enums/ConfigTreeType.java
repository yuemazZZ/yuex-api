package cn.yuex.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 配置类型（配置域）
 *
 * <p>对应 {@code sys_config_tree.config_type} 与字典 {@code sys_config_tree_type}。
 * 同一张 {@code sys_config_tree} 表按该字段存多套互不相干的树，一个枚举值即一棵树；
 * 树内的 {@code parent_id} 只在本类型下有含义，故按树查询必须带该条件。</p>
 *
 * <p>{@code code} 必须与字典 {@code sys_config_tree_type} 的 {@code dict_value} 一致
 * （同 {@code FlowBusinessType} 与字典 {@code biz_flow_business_type} 的约定），
 * 前端下拉筛选与 DictTag 回显都走该字典，新增配置域时两处同步。</p>
 *
 * @author yuex
 */
@Getter
@AllArgsConstructor
public enum ConfigTreeType {

    /**
     * 事故级别
     */
    ACCIDENT_LEVEL("accident_level", "事故级别"),

    /**
     * 隐患来源（隐患的「隐患来源」用配置树维护；见 {@code BizHazard.hazardSource}）
     */
    HAZARD_SOURCE("hazard_source", "隐患来源"),

    /**
     * 奖励原因（隐患奖惩的「奖励原因」用配置树维护，存单个节点 ID；见 {@code BizHazardReward.rewardReason}）
     */
    REWARD_REASON("reward_reason", "奖励原因"),

    /**
     * 作业地点（检修作业的「作业地点」用配置树维护，存单个节点 ID；见 {@code BizMaintenanceWork.workLocation}）
     */
    WORK_LOCATION("work_location", "作业地点"),
    ;

    /**
     * 类型编码
     */
    private final String code;

    /**
     * 类型说明
     */
    private final String info;

}
