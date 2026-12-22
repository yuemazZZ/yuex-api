package cn.axdxa.biz.ai.agent.service.impl;

import cn.axdxa.biz.ai.agent.domain.AiAgent;
import cn.axdxa.biz.ai.agent.domain.AiAgentCallerAgent;
import cn.axdxa.biz.ai.agent.domain.AiAgentVersion;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentBo;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentStatusBo;
import cn.axdxa.biz.ai.agent.domain.dto.AgentConfigDTO;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentVersionVo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentVo;
import cn.axdxa.biz.ai.agent.mapper.AiAgentCallerAgentMapper;
import cn.axdxa.biz.ai.agent.mapper.AiAgentMapper;
import cn.axdxa.biz.ai.agent.mapper.AiAgentVersionMapper;
import cn.axdxa.biz.ai.agent.service.IAiAgentService;
import cn.axdxa.biz.ai.agent.support.AgentConfigCodec;
import cn.axdxa.biz.ai.agent.support.AgentConfigValidator;
import cn.axdxa.biz.ai.service.IAiModelResolver;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.satoken.utils.LoginHelper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * AI 智能体定义与版本管理 Service 实现
 *
 * @author axdxa
 * @date 2026-12-22
 */
@RequiredArgsConstructor
@Service
public class AiAgentServiceImpl implements IAiAgentService {

    /** 智能体 Mapper */
    private final AiAgentMapper baseMapper;

    /** 版本 Mapper */
    private final AiAgentVersionMapper versionMapper;

    /** 调用方授权 Mapper（删除时清理授权） */
    private final AiAgentCallerAgentMapper callerAgentMapper;

    /** 配置校验器 */
    private final AgentConfigValidator configValidator;

    /** 统一模型解析器（发布时校验模型可用） */
    private final IAiModelResolver modelResolver;

    /**
     * 分页查询智能体列表
     *
     * @param agentName 名称（模糊）
     * @param agentCode 编码（模糊）
     * @param status    状态（0启用 1停用）
     * @param pageQuery 分页参数
     * @return 智能体分页列表
     */
    @Override
    public TableDataInfo<AiAgentVo> queryPageList(String agentName, String agentCode, String status, PageQuery pageQuery) {
        LambdaQueryWrapper<AiAgent> lqw = Wrappers.lambdaQuery();
        lqw.like(StringUtils.isNotBlank(agentName), AiAgent::getAgentName, StringUtils.trim(agentName));
        lqw.like(StringUtils.isNotBlank(agentCode), AiAgent::getAgentCode, StringUtils.trim(agentCode));
        lqw.eq(StringUtils.isNotBlank(status), AiAgent::getStatus, StringUtils.trim(status));
        lqw.orderByAsc(AiAgent::getSortOrder).orderByDesc(AiAgent::getCreateTime).orderByDesc(AiAgent::getAgentId);
        Page<AiAgent> entityPage = baseMapper.selectPage(pageQuery.build(), lqw);
        List<AiAgentVo> voList = new ArrayList<>();
        for (AiAgent agent : entityPage.getRecords()) {
            voList.add(toVo(agent, false));
        }
        Page<AiAgentVo> voPage = new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        voPage.setRecords(voList);
        return TableDataInfo.build(voPage);
    }

    /**
     * 查询智能体详情（含当前草稿配置）
     *
     * @param agentId 智能体ID
     * @return 详情；不存在返回 null
     */
    @Override
    public AiAgentVo queryById(Long agentId) {
        if (agentId == null) {
            return null;
        }
        AiAgent agent = baseMapper.selectById(agentId);
        return agent == null ? null : toVo(agent, true);
    }

    /**
     * 新建智能体（同时创建 v1 草稿，初始为停用状态）
     *
     * @param bo 智能体与配置
     * @return 新智能体ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insertByBo(AiAgentBo bo) {
        if (bo == null) {
            throw new ServiceException("智能体信息不能为空");
        }
        String code = StringUtils.trimToNull(bo.getAgentCode());
        if (code == null || !code.matches("^[a-z][a-z0-9_]{2,63}$")) {
            throw new ServiceException("智能体编码需以小写字母开头，仅包含小写字母、数字、下划线，长度 3~64");
        }
        Long count = baseMapper.selectCount(Wrappers.<AiAgent>lambdaQuery().eq(AiAgent::getAgentCode, code));
        if (count != null && count > 0) {
            throw new ServiceException("智能体编码已存在，请更换其他编码");
        }
        // 1. 校验配置结构并补齐默认值
        configValidator.validateForSave(bo.getConfig());

        // 2. 新建智能体：首次发布前为停用，草稿/发布指针由后续步骤设置
        AiAgent entity = new AiAgent();
        entity.setAgentCode(code);
        entity.setAgentName(bo.getAgentName() == null ? null : bo.getAgentName().trim());
        entity.setDescription(bo.getDescription());
        entity.setIcon(bo.getIcon());
        entity.setStatus("1");
        entity.setSortOrder(bo.getSortOrder() == null ? 0 : bo.getSortOrder());
        entity.setRemark(bo.getRemark());
        entity.setDelFlag("0");
        try {
            baseMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            throw new ServiceException("智能体编码已存在（已删除智能体使用过的编码不可复用），请更换其他编码");
        }

        // 3. 创建 v1 草稿
        AiAgentVersion version = new AiAgentVersion();
        version.setAgentId(entity.getAgentId());
        version.setVersionNo(1);
        version.setConfigJson(AgentConfigCodec.toJson(bo.getConfig()));
        version.setChangeLog("初始版本");
        versionMapper.insert(version);

        // 4. 回写草稿指针
        AiAgent pointer = new AiAgent();
        pointer.setAgentId(entity.getAgentId());
        pointer.setDraftVersionId(version.getVersionId());
        baseMapper.updateById(pointer);
        return entity.getAgentId();
    }

    /**
     * 保存基本信息与草稿配置（已发布则自动克隆新草稿，不影响线上）
     *
     * @param bo 智能体与配置
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateByBo(AiAgentBo bo) {
        if (bo == null || bo.getAgentId() == null) {
            throw new ServiceException("智能体ID不能为空");
        }
        AiAgent existing = requireAgent(bo.getAgentId());
        // 编码创建后不可修改；未传（null）视为保留
        if (bo.getAgentCode() != null && !Objects.equals(bo.getAgentCode(), existing.getAgentCode())) {
            throw new ServiceException("智能体编码创建后不可修改");
        }
        configValidator.validateForSave(bo.getConfig());
        String configJson = AgentConfigCodec.toJson(bo.getConfig());

        AiAgentVersion draft = existing.getDraftVersionId() == null ? null : versionMapper.selectById(existing.getDraftVersionId());
        Long newDraftId = null;
        if (draft != null && draft.getPublishTime() == null) {
            // 1. 当前草稿尚未发布：原地更新配置（条件 publish_time IS NULL 保证不会改到已发布快照）
            AiAgentVersion versionUpdate = new AiAgentVersion();
            versionUpdate.setConfigJson(configJson);
            int rows = versionMapper.update(versionUpdate, Wrappers.<AiAgentVersion>lambdaUpdate()
                .eq(AiAgentVersion::getVersionId, draft.getVersionId())
                .isNull(AiAgentVersion::getPublishTime));
            if (rows == 0) {
                throw new ServiceException("当前草稿状态已变化，请刷新后重试");
            }
        } else {
            // 2. 没有草稿或草稿已发布：克隆为下一个版本号的草稿，已发布快照保持不动
            AiAgentVersion version = new AiAgentVersion();
            version.setAgentId(existing.getAgentId());
            version.setVersionNo(nextVersionNo(existing.getAgentId()));
            version.setSourceVersionId(draft == null ? existing.getPublishedVersionId() : draft.getVersionId());
            version.setConfigJson(configJson);
            try {
                versionMapper.insert(version);
            } catch (DuplicateKeyException e) {
                throw new ServiceException("版本号冲突，请刷新后重试");
            }
            newDraftId = version.getVersionId();
        }

        // 3. 更新基本信息；仅当生成新草稿时移动草稿指针
        AiAgent update = new AiAgent();
        update.setAgentId(existing.getAgentId());
        update.setAgentName(bo.getAgentName() == null ? null : bo.getAgentName().trim());
        update.setDescription(bo.getDescription());
        update.setIcon(bo.getIcon());
        update.setSortOrder(bo.getSortOrder() == null ? existing.getSortOrder() : bo.getSortOrder());
        update.setRemark(bo.getRemark());
        if (newDraftId != null) {
            update.setDraftVersionId(newDraftId);
        }
        baseMapper.updateById(update);
    }

    /**
     * 删除智能体（仅从未发布过的草稿可删）
     *
     * @param agentId 智能体ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long agentId) {
        AiAgent agent = requireAgent(agentId);
        if (agent.getPublishedVersionId() != null) {
            throw new ServiceException("已发布过的智能体只能停用，不能删除");
        }
        // 物理删除草稿版本与调用方授权，再逻辑删除智能体
        versionMapper.delete(Wrappers.<AiAgentVersion>lambdaQuery().eq(AiAgentVersion::getAgentId, agentId));
        callerAgentMapper.delete(Wrappers.<AiAgentCallerAgent>lambdaQuery().eq(AiAgentCallerAgent::getAgentId, agentId));
        baseMapper.deleteById(agentId);
    }

    /**
     * 发布当前草稿（校验模型可用后冻结快照并切换发布指针）
     *
     * @param agentId   智能体ID
     * @param changeLog 变更说明
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long agentId, String changeLog) {
        AiAgent agent = requireAgent(agentId);
        AiAgentVersion version = agent.getDraftVersionId() == null ? null : versionMapper.selectById(agent.getDraftVersionId());
        if (version == null) {
            throw new ServiceException("智能体没有可发布的草稿");
        }
        if (version.getPublishTime() != null) {
            throw new ServiceException("当前没有待发布的新草稿，请先编辑保存后再发布");
        }
        // 1. 发布前强校验：配置结构 + 模型在 agent 场景可用 + 参数不越界
        AgentConfigDTO config = AgentConfigCodec.fromJson(version.getConfigJson());
        configValidator.validateForPublish(config, modelResolver);

        // 2. 冻结快照（条件 publish_time IS NULL，保证已发布版本不可改写）
        AiAgentVersion versionUpdate = new AiAgentVersion();
        versionUpdate.setPublishTime(new Date());
        versionUpdate.setPublishBy(LoginHelper.getUserId());
        if (StringUtils.isNotBlank(changeLog)) {
            versionUpdate.setChangeLog(changeLog.trim());
        }
        int vrows = versionMapper.update(versionUpdate, Wrappers.<AiAgentVersion>lambdaUpdate()
            .eq(AiAgentVersion::getVersionId, version.getVersionId())
            .isNull(AiAgentVersion::getPublishTime));
        if (vrows == 0) {
            throw new ServiceException("当前草稿已被发布或状态已变化，请刷新后重试");
        }

        // 3. 切换发布指针并启用（乐观条件：草稿与发布指针保持调用前读取到的值）
        LambdaUpdateWrapper<AiAgent> auw = Wrappers.<AiAgent>lambdaUpdate()
            .eq(AiAgent::getAgentId, agentId)
            .eq(AiAgent::getDraftVersionId, version.getVersionId());
        if (agent.getPublishedVersionId() == null) {
            auw.isNull(AiAgent::getPublishedVersionId);
        } else {
            auw.eq(AiAgent::getPublishedVersionId, agent.getPublishedVersionId());
        }
        AiAgent agentUpdate = new AiAgent();
        agentUpdate.setPublishedVersionId(version.getVersionId());
        agentUpdate.setStatus("0");
        int arows = baseMapper.update(agentUpdate, auw);
        if (arows == 0) {
            throw new ServiceException("发布状态已变化，请刷新后重试");
        }
    }

    /**
     * 启用 / 停用智能体
     *
     * @param bo 智能体ID与目标状态
     */
    @Override
    public void changeStatus(AiAgentStatusBo bo) {
        if (bo == null || bo.getAgentId() == null) {
            throw new ServiceException("智能体ID不能为空");
        }
        String status = StringUtils.trimToNull(bo.getStatus());
        if (!"0".equals(status) && !"1".equals(status)) {
            throw new ServiceException("状态只能为 0（启用）或 1（停用）");
        }
        AiAgent agent = requireAgent(bo.getAgentId());
        if ("0".equals(status) && agent.getPublishedVersionId() == null) {
            throw new ServiceException("智能体尚未发布，不能启用，请先发布");
        }
        AiAgent update = new AiAgent();
        update.setAgentId(agent.getAgentId());
        update.setStatus(status);
        baseMapper.updateById(update);
    }

    /**
     * 查询版本列表（不含配置正文）
     *
     * @param agentId 智能体ID
     * @return 版本列表（版本号倒序）
     */
    @Override
    public List<AiAgentVersionVo> listVersions(Long agentId) {
        AiAgent agent = requireAgent(agentId);
        List<AiAgentVersion> versions = versionMapper.selectList(Wrappers.<AiAgentVersion>lambdaQuery()
            .eq(AiAgentVersion::getAgentId, agentId)
            .orderByDesc(AiAgentVersion::getVersionNo));
        List<AiAgentVersionVo> list = new ArrayList<>();
        for (AiAgentVersion version : versions) {
            list.add(toVersionVo(version, agent, false));
        }
        return list;
    }

    /**
     * 查询某版本详情（含配置）
     *
     * @param versionId 版本ID
     * @return 版本详情；不存在返回 null
     */
    @Override
    public AiAgentVersionVo getVersion(Long versionId) {
        if (versionId == null) {
            return null;
        }
        AiAgentVersion version = versionMapper.selectById(versionId);
        if (version == null) {
            return null;
        }
        AiAgent agent = baseMapper.selectById(version.getAgentId());
        return toVersionVo(version, agent, true);
    }

    /**
     * 以历史版本为底新建草稿（回滚的前半步，之后仍需发布）
     *
     * @param agentId   智能体ID
     * @param versionId 来源版本ID
     * @return 新草稿版本ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDraftFromVersion(Long agentId, Long versionId) {
        AiAgent agent = requireAgent(agentId);
        AiAgentVersion source = versionMapper.selectById(versionId);
        if (source == null || !Objects.equals(source.getAgentId(), agentId)) {
            throw new ServiceException("来源版本不存在或不属于当前智能体");
        }
        AiAgentVersion currentDraft = agent.getDraftVersionId() == null ? null : versionMapper.selectById(agent.getDraftVersionId());
        if (currentDraft != null && currentDraft.getPublishTime() == null
            && !Objects.equals(currentDraft.getVersionId(), agent.getPublishedVersionId())) {
            throw new ServiceException("当前已有未发布的草稿，请先发布或继续编辑后再回滚");
        }
        AiAgentVersion draft = new AiAgentVersion();
        draft.setAgentId(agentId);
        draft.setVersionNo(nextVersionNo(agentId));
        draft.setSourceVersionId(versionId);
        draft.setConfigJson(source.getConfigJson());
        draft.setChangeLog("基于版本 v" + source.getVersionNo() + " 新建草稿");
        try {
            versionMapper.insert(draft);
        } catch (DuplicateKeyException e) {
            throw new ServiceException("版本号冲突，请刷新后重试");
        }
        AiAgent pointer = new AiAgent();
        pointer.setAgentId(agentId);
        pointer.setDraftVersionId(draft.getVersionId());
        baseMapper.updateById(pointer);
        return draft.getVersionId();
    }

    /**
     * 读取未删除的智能体
     *
     * @param agentId 智能体ID
     * @return 智能体实体
     */
    private AiAgent requireAgent(Long agentId) {
        AiAgent agent = agentId == null ? null : baseMapper.selectById(agentId);
        if (agent == null) {
            throw new ServiceException("智能体不存在或已删除");
        }
        return agent;
    }

    /**
     * 取下一个版本号
     *
     * @param agentId 智能体ID
     * @return 下一个版本号
     */
    private int nextVersionNo(Long agentId) {
        AiAgentVersion last = versionMapper.selectOne(Wrappers.<AiAgentVersion>lambdaQuery()
            .eq(AiAgentVersion::getAgentId, agentId)
            .orderByDesc(AiAgentVersion::getVersionNo)
            .last("limit 1"));
        return last == null ? 1 : last.getVersionNo() + 1;
    }

    /**
     * 实体转列表 / 详情 VO
     *
     * @param agent      智能体实体
     * @param withConfig 是否附带草稿配置
     * @return VO
     */
    private AiAgentVo toVo(AiAgent agent, boolean withConfig) {
        AiAgentVo vo = new AiAgentVo();
        BeanUtils.copyProperties(agent, vo);
        AiAgentVersion draft = agent.getDraftVersionId() == null ? null : versionMapper.selectById(agent.getDraftVersionId());
        AiAgentVersion published = agent.getPublishedVersionId() == null ? null : versionMapper.selectById(agent.getPublishedVersionId());
        if (draft != null) {
            vo.setDraftVersionNo(draft.getVersionNo());
        }
        if (published != null) {
            vo.setPublishedVersionNo(published.getVersionNo());
            vo.setPublishedTime(published.getPublishTime());
        }
        if (agent.getPublishedVersionId() == null) {
            vo.setState("UNPUBLISHED");
        } else {
            vo.setState("0".equals(agent.getStatus()) ? "PUBLISHED" : "DISABLED");
        }
        AgentConfigDTO config = draft == null ? null : AgentConfigCodec.fromJsonOrNull(draft.getConfigJson());
        if (config != null) {
            if (config.getModel() != null) {
                vo.setDefaultModelCode(config.getModel().getDefaultModelCode());
            }
            if (withConfig) {
                vo.setDraftConfig(config);
            }
        }
        return vo;
    }

    /**
     * 版本实体转 VO
     *
     * @param version    版本实体
     * @param agent      所属智能体（可空）
     * @param withConfig 是否附带配置
     * @return VO
     */
    private AiAgentVersionVo toVersionVo(AiAgentVersion version, AiAgent agent, boolean withConfig) {
        AiAgentVersionVo vo = new AiAgentVersionVo();
        BeanUtils.copyProperties(version, vo);
        vo.setDraft(version.getPublishTime() == null);
        vo.setPublished(agent != null && Objects.equals(agent.getPublishedVersionId(), version.getVersionId()));
        vo.setCurrentDraft(agent != null && Objects.equals(agent.getDraftVersionId(), version.getVersionId()));
        if (withConfig) {
            vo.setConfig(AgentConfigCodec.fromJsonOrNull(version.getConfigJson()));
        }
        return vo;
    }
}
