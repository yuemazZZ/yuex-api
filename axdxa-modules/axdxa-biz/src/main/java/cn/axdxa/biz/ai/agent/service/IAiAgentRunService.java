package cn.axdxa.biz.ai.agent.service;

import cn.axdxa.biz.ai.agent.domain.bo.AiAgentRunQueryBo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentRunVo;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;

/**
 * AI 智能体运行记录 Service 接口
 *
 * @author axdxa
 * @date 2026-12-22
 */
public interface IAiAgentRunService {

    /**
     * 分页查询运行记录（不返回输入输出内容）
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 运行记录分页
     */
    TableDataInfo<AiAgentRunVo> queryPageList(AiAgentRunQueryBo bo, PageQuery pageQuery);

    /**
     * 查询运行记录详情
     *
     * @param runId          运行记录ID
     * @param includeContent 是否有权限查看调试内容
     * @return 运行记录详情；不存在返回 null
     */
    AiAgentRunVo queryById(Long runId, boolean includeContent);

    /**
     * 删除超过保留期的运行记录（SnailJob 清理任务调用）
     *
     * @return 删除的记录数
     */
    int cleanExpiredRuns();
}
