package cn.axdxa.biz.flow.mapper;

import cn.axdxa.biz.flow.domain.BizFlowInstance;
import cn.axdxa.biz.flow.domain.vo.BizFlowInstanceVo;
import cn.axdxa.common.mybatis.core.mapper.BaseMapperPlus;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;

import java.util.Date;

/**
 * 流程实例Mapper接口
 *
 * @author axdxa
 * @date 2026-09-07
 */
public interface BizFlowInstanceMapper extends BaseMapperPlus<BizFlowInstance, BizFlowInstanceVo> {

    /**
     * 分页查询「我的发起」（当前发起人 ∪ 曾在任一轮发起过）
     *
     * <p>单表 {@code selectVoPage} 表达不了：换人重走会把实例的 {@code initiatorId} 改写为重走者，
     * 原发起人只能靠 {@code biz_flow_history} 的发起记录找回，两个来源必须 UNION。SQL 见
     * {@code resources/mapper/flow/BizFlowInstanceMapper.xml}。</p>
     *
     * <p>与内置方法不同，调用方要留意：自定义 SQL 不会自动追加 {@code @TableLogic} 条件，
     * 两张表的 {@code del_flag} 已在 SQL 里显式带上。</p>
     *
     * @param page           分页参数
     * @param userId         当前用户ID
     * @param businessType   业务类型（可空，空则不限）
     * @param title          流程标题（可空，模糊匹配）
     * @param status         实例状态（可空，空则不限）
     * @param beginTime      发起时间范围起（可空）
     * @param endTime        发起时间范围止（可空）
     * @param submitAction   「发起」的动作码（传 {@code HistoryAction.SUBMIT.getCode()}，不写死在 XML 里，免得枚举改了 SQL 不跟着改）
     * @param resubmitAction 「重新提交」的动作码（传 {@code HistoryAction.RESUBMIT.getCode()}）
     * @return 我的发起分页列表
     */
    Page<BizFlowInstanceVo> selectInitiatedPage(@Param("page") Page<BizFlowInstanceVo> page,
                                                @Param("userId") Long userId,
                                                @Param("businessType") String businessType,
                                                @Param("title") String title,
                                                @Param("status") String status,
                                                @Param("beginTime") Date beginTime,
                                                @Param("endTime") Date endTime,
                                                @Param("submitAction") String submitAction,
                                                @Param("resubmitAction") String resubmitAction);

}
