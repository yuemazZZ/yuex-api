package cn.axdxa.system.domain.bo;

import lombok.Data;

import java.util.List;

/**
 * 用户常用功能保存业务对象
 *
 * <p>语义：入参即「该用户最终想看到的全部条目」，列表顺序即展示顺序。
 * 未出现在入参里的默认条目会被后端写成显式隐藏，故传空列表等价于「什么都不展示」。</p>
 *
 * @author axdxa
 * @date 2026-09-13
 */
@Data
public class MyQuickEntryBo {

    /**
     * 用户选中的条目ID（列表顺序即展示顺序）
     */
    private List<Long> entryIds;

}
