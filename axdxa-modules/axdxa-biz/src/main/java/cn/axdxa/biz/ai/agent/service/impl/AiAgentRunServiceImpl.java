package cn.axdxa.biz.ai.agent.service.impl;

import cn.axdxa.biz.ai.agent.domain.AiAgentRun;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentRunQueryBo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentRunVo;
import cn.axdxa.biz.ai.agent.enums.AiAgentCallerType;
import cn.axdxa.biz.ai.agent.mapper.AiAgentRunMapper;
import cn.axdxa.biz.ai.agent.service.IAiAgentRunService;
import cn.axdxa.biz.ai.config.AiProperties;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * AI 智能体运行记录 Service 实现（含供 SnailJob 清理任务调用的过期记录清理）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class AiAgentRunServiceImpl implements IAiAgentRunService {

    /** 运行记录 Mapper */
    private final AiAgentRunMapper baseMapper;

    /** AI 模块配置（保留天数） */
    private final AiProperties aiProperties;

    /**
     * 分页查询运行记录（不返回输入输出内容）
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 运行记录分页
     */
    @Override
    public TableDataInfo<AiAgentRunVo> queryPageList(AiAgentRunQueryBo bo, PageQuery pageQuery) {
        AiAgentRunQueryBo query = bo == null ? new AiAgentRunQueryBo() : bo;
        LambdaQueryWrapper<AiAgentRun> lqw = Wrappers.lambdaQuery();
        lqw.eq(query.getAgentId() != null, AiAgentRun::getAgentId, query.getAgentId());
        lqw.eq(StringUtils.isNotBlank(query.getAgentCode()), AiAgentRun::getAgentCode, StringUtils.trim(query.getAgentCode()));
        lqw.eq(query.getCallerId() != null, AiAgentRun::getCallerId, query.getCallerId());
        lqw.eq(StringUtils.isNotBlank(query.getCallerType()), AiAgentRun::getCallerType, StringUtils.trim(query.getCallerType()));
        lqw.eq(StringUtils.isNotBlank(query.getStatus()), AiAgentRun::getStatus, StringUtils.trim(query.getStatus()));
        lqw.ge(query.getBeginTime() != null, AiAgentRun::getCreateTime, query.getBeginTime());
        lqw.le(query.getEndTime() != null, AiAgentRun::getCreateTime, query.getEndTime());
        lqw.orderByDesc(AiAgentRun::getCreateTime).orderByDesc(AiAgentRun::getRunId);
        Page<AiAgentRun> entityPage = baseMapper.selectPage(pageQuery.build(), lqw);
        List<AiAgentRunVo> voList = new ArrayList<>();
        for (AiAgentRun run : entityPage.getRecords()) {
            voList.add(toVo(run, false));
        }
        Page<AiAgentRunVo> voPage = new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        voPage.setRecords(voList);
        return TableDataInfo.build(voPage);
    }

    /**
     * 查询运行记录详情
     *
     * @param runId          运行记录ID
     * @param includeContent 是否有权限查看调试内容
     * @return 运行记录详情；不存在返回 null
     */
    @Override
    public AiAgentRunVo queryById(Long runId, boolean includeContent) {
        if (runId == null) {
            return null;
        }
        AiAgentRun run = baseMapper.selectById(runId);
        if (run == null) {
            return null;
        }
        return toVo(run, includeContent);
    }

    /**
     * 删除超过保留期的运行记录
     *
     * @return 删除的记录数
     */
    @Override
    public int cleanExpiredRuns() {
        int days = Math.max(1, aiProperties.getRunRetentionDays());
        Date cutoff = new Date(System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L);
        int rows = baseMapper.delete(Wrappers.<AiAgentRun>lambdaQuery().lt(AiAgentRun::getCreateTime, cutoff));
        log.info("AI 智能体运行记录清理完成，保留天数={}，删除={}", days, rows);
        return rows;
    }

    /**
     * 实体转 VO
     *
     * @param run            运行记录
     * @param includeContent 是否返回调试内容（仅 ADMIN_DEBUG 且显式允许）
     * @return VO
     */
    private AiAgentRunVo toVo(AiAgentRun run, boolean includeContent) {
        AiAgentRunVo vo = new AiAgentRunVo();
        BeanUtils.copyProperties(run, vo);
        boolean canShowContent = includeContent && AiAgentCallerType.ADMIN_DEBUG.getCode().equals(run.getCallerType());
        if (!canShowContent) {
            vo.setInputText(null);
            vo.setOutputText(null);
        }
        return vo;
    }
}
