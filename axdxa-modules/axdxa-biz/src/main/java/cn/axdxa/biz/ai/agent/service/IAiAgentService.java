package cn.axdxa.biz.ai.agent.service;

import cn.axdxa.biz.ai.agent.domain.bo.AiAgentBo;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentStatusBo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentVersionVo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentVo;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;

import java.util.List;

/**
 * AI 智能体定义与版本管理 Service 接口
 *
 * @author axdxa
 * @date 2026-12-22
 */
public interface IAiAgentService {

    /**
     * 分页查询智能体列表
     *
     * @param agentName 名称（模糊）
     * @param agentCode 编码（模糊）
     * @param status    状态（0启用 1停用）
     * @param pageQuery 分页参数
     * @return 智能体分页列表
     */
    TableDataInfo<AiAgentVo> queryPageList(String agentName, String agentCode, String status, PageQuery pageQuery);

    /**
     * 查询智能体详情（含当前草稿配置）
     *
     * @param agentId 智能体ID
     * @return 详情；不存在返回 null
     */
    AiAgentVo queryById(Long agentId);

    /**
     * 新建智能体（同时创建 v1 草稿，初始为停用状态）
     *
     * @param bo 智能体与配置
     * @return 新智能体ID
     */
    Long insertByBo(AiAgentBo bo);

    /**
     * 保存基本信息与草稿配置（已发布则自动克隆新草稿，不影响线上）
     *
     * @param bo 智能体与配置
     */
    void updateByBo(AiAgentBo bo);

    /**
     * 删除智能体（仅从未发布过的草稿可删）
     *
     * @param agentId 智能体ID
     */
    void deleteById(Long agentId);

    /**
     * 发布当前草稿（校验模型可用后冻结快照并切换发布指针）
     *
     * @param agentId   智能体ID
     * @param changeLog 变更说明
     */
    void publish(Long agentId, String changeLog);

    /**
     * 启用 / 停用智能体
     *
     * @param bo 智能体ID与目标状态
     */
    void changeStatus(AiAgentStatusBo bo);

    /**
     * 查询版本列表（不含配置正文）
     *
     * @param agentId 智能体ID
     * @return 版本列表（版本号倒序）
     */
    List<AiAgentVersionVo> listVersions(Long agentId);

    /**
     * 查询某版本详情（含配置）
     *
     * @param versionId 版本ID
     * @return 版本详情；不存在返回 null
     */
    AiAgentVersionVo getVersion(Long versionId);

    /**
     * 以历史版本为底新建草稿（回滚的前半步，之后仍需发布）
     *
     * @param agentId   智能体ID
     * @param versionId 来源版本ID
     * @return 新草稿版本ID
     */
    Long createDraftFromVersion(Long agentId, Long versionId);
}
