package cn.axdxa.biz.ai.agent.service;

import cn.axdxa.biz.ai.agent.domain.AiAgentCaller;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentCallerAgentBo;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentCallerBo;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentCallerQueryBo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentCallerSecretVo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentCallerVo;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;

/**
 * AI 智能体外部调用方 Service 接口
 *
 * @author axdxa
 * @date 2026-12-22
 */
public interface IAiAgentCallerService {

    /**
     * 分页查询调用方
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 调用方分页
     */
    TableDataInfo<AiAgentCallerVo> queryPageList(AiAgentCallerQueryBo bo, PageQuery pageQuery);

    /**
     * 查询调用方详情
     *
     * @param callerId 调用方ID
     * @return 详情；不存在返回 null
     */
    AiAgentCallerVo queryById(Long callerId);

    /**
     * 新建调用方并一次性返回 appKey / appSecret
     *
     * @param bo 调用方信息
     * @return 一次性密钥信息
     */
    AiAgentCallerSecretVo insertByBo(AiAgentCallerBo bo);

    /**
     * 修改调用方基础信息（不改密钥与授权）
     *
     * @param bo 调用方信息
     */
    void updateByBo(AiAgentCallerBo bo);

    /**
     * 重置签名密钥（旧密钥立即失效，一次性返回新密钥）
     *
     * @param callerId 调用方ID
     * @return 一次性密钥信息
     */
    AiAgentCallerSecretVo resetSecret(Long callerId);

    /**
     * 整体替换调用方可调用的智能体授权
     *
     * @param bo 调用方ID与智能体ID列表
     */
    void updateAgents(AiAgentCallerAgentBo bo);

    /**
     * 删除调用方（已产生调用记录的仅允许停用）
     *
     * @param callerId 调用方ID
     */
    void deleteById(Long callerId);

    /**
     * 按 AppKey 查询调用方（供签名认证使用，包含密文，不得直接返回给前端）
     *
     * @param appKey AppKey
     * @return 调用方实体；不存在返回 null
     */
    AiAgentCaller getByAppKey(String appKey);

    /**
     * 判断调用方是否已被授权调用指定智能体
     *
     * @param callerId 调用方ID
     * @param agentId  智能体ID
     * @return 是否已授权
     */
    boolean isAgentGranted(Long callerId, Long agentId);
}
