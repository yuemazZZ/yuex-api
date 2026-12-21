package cn.axdxa.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 配置类型（配置域）
 *
 * <p>当前模板未启用多级配置（{@code sys_config_tree}），枚举值已清空，保留字段骨架与文件占位；
 * 启用时在此补充配置域枚举值（{@code code} 需与字典 {@code sys_config_tree_type} 的
 * {@code dict_value} 保持一致），并同步初始化菜单、字典数据与前端页面。</p>
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum ConfigTreeType {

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
