package cn.axdxa.biz.flow.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 下一节点待指定审批人的候选池
 *
 * <p>仅当「即将激活的下一个审批节点」配置了 pickAssignee = 1 时返回，
 * 供审批弹窗把该节点配置的 user / role / expr 解析结果作为可选项。</p>
 *
 * @author axdxa
 */
@Data
public class NextApproverVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 下一个审批节点ID */
    private Long nodeId;

    /** 下一个审批节点名称 */
    private String nodeName;

    /** 该节点的审批方式（single单人 all会签 any或签），供弹窗决定单选/多选 */
    private String approveMode;

    /** 候选审批人 */
    private List<Candidate> candidates;

    /**
     * 候选审批人
     */
    @Data
    public static class Candidate implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 用户ID */
        private Long userId;

        /** 用户昵称 */
        private String nickName;
    }
}
