package cn.axdxa.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 业务类型（站内信 sys_message.business_type）
 *
 * <p>当前模板未接入具体业务类型，枚举值已清空、保留字段骨架；
 * 接入业务时在此补充枚举值（{@code code} 需与字典 {@code biz_business_type} 的
 * {@code dict_value} 保持一致），并同步流程通知映射。</p>
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum BizBusinessType {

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
