package cn.axdxa.biz.flow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 审批拓展字段类型
 *
 * @author axdxa
 */
@Getter
@AllArgsConstructor
public enum ExtFieldType {
    /**
     * 文本
     */
    TEXT("text", "文本"),
    /**
     * 图片
     */
    IMAGE("image", "图片"),
    /**
     * 附件
     */
    FILE("file", "附件"),
    /**
     * JSON对象
     */
    JSON("json", "JSON对象");

    private final String code;
    private final String info;

}
