package cn.axdxa.biz.ai.agent.service.impl;

import cn.axdxa.biz.ai.agent.domain.AiAgent;
import cn.axdxa.biz.ai.agent.domain.AiAgentCaller;
import cn.axdxa.biz.ai.agent.domain.AiAgentCallerAgent;
import cn.axdxa.biz.ai.agent.domain.AiAgentRun;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentCallerAgentBo;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentCallerBo;
import cn.axdxa.biz.ai.agent.domain.bo.AiAgentCallerQueryBo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentCallerSecretVo;
import cn.axdxa.biz.ai.agent.domain.vo.AiAgentCallerVo;
import cn.axdxa.biz.ai.agent.mapper.AiAgentCallerAgentMapper;
import cn.axdxa.biz.ai.agent.mapper.AiAgentCallerMapper;
import cn.axdxa.biz.ai.agent.mapper.AiAgentMapper;
import cn.axdxa.biz.ai.agent.mapper.AiAgentRunMapper;
import cn.axdxa.biz.ai.agent.service.IAiAgentCallerService;
import cn.axdxa.biz.ai.security.AiCredentialCipher;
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

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * AI 智能体外部调用方 Service 实现
 *
 * @author axdxa
 * @date 2026-12-22
 */
@RequiredArgsConstructor
@Service
public class AiAgentCallerServiceImpl implements IAiAgentCallerService {

    /** 安全随机数（生成 appKey / appSecret） */
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /** 调用方 Mapper */
    private final AiAgentCallerMapper baseMapper;

    /** 调用方授权 Mapper */
    private final AiAgentCallerAgentMapper callerAgentMapper;

    /** 智能体 Mapper（校验授权目标存在） */
    private final AiAgentMapper agentMapper;

    /** 运行记录 Mapper（删除时检查是否已使用） */
    private final AiAgentRunMapper runMapper;

    /** 凭据加解密组件（复用主密钥，AAD 绑定 callerId） */
    private final AiCredentialCipher credentialCipher;

    /**
     * 分页查询调用方
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 调用方分页
     */
    @Override
    public TableDataInfo<AiAgentCallerVo> queryPageList(AiAgentCallerQueryBo bo, PageQuery pageQuery) {
        AiAgentCallerQueryBo query = bo == null ? new AiAgentCallerQueryBo() : bo;
        LambdaQueryWrapper<AiAgentCaller> lqw = Wrappers.lambdaQuery();
        lqw.like(StringUtils.isNotBlank(query.getCallerName()), AiAgentCaller::getCallerName, StringUtils.trim(query.getCallerName()));
        lqw.like(StringUtils.isNotBlank(query.getCallerCode()), AiAgentCaller::getCallerCode, StringUtils.trim(query.getCallerCode()));
        lqw.eq(StringUtils.isNotBlank(query.getStatus()), AiAgentCaller::getStatus, StringUtils.trim(query.getStatus()));
        lqw.orderByDesc(AiAgentCaller::getCreateTime).orderByDesc(AiAgentCaller::getCallerId);
        Page<AiAgentCaller> entityPage = baseMapper.selectPage(pageQuery.build(), lqw);
        List<AiAgentCallerVo> voList = new ArrayList<>();
        for (AiAgentCaller caller : entityPage.getRecords()) {
            voList.add(toVo(caller));
        }
        Page<AiAgentCallerVo> voPage = new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        voPage.setRecords(voList);
        return TableDataInfo.build(voPage);
    }

    /**
     * 查询调用方详情
     *
     * @param callerId 调用方ID
     * @return 详情；不存在返回 null
     */
    @Override
    public AiAgentCallerVo queryById(Long callerId) {
        if (callerId == null) {
            return null;
        }
        AiAgentCaller caller = baseMapper.selectById(callerId);
        return caller == null ? null : toVo(caller);
    }

    /**
     * 新建调用方并一次性返回 appKey / appSecret
     *
     * @param bo 调用方信息
     * @return 一次性密钥信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiAgentCallerSecretVo insertByBo(AiAgentCallerBo bo) {
        if (bo == null) {
            throw new ServiceException("调用方信息不能为空");
        }
        String code = StringUtils.trimToNull(bo.getCallerCode());
        if (code == null || !code.matches("^[a-z][a-z0-9_-]{2,63}$")) {
            throw new ServiceException("调用方编码需以小写字母开头，仅包含小写字母、数字、下划线、中划线，长度 3~64");
        }
        Long count = baseMapper.selectCount(Wrappers.<AiAgentCaller>lambdaQuery().eq(AiAgentCaller::getCallerCode, code));
        if (count != null && count > 0) {
            throw new ServiceException("调用方编码已存在");
        }
        // 1. 生成 appKey 与签名密钥（只显示一次，服务端只保存密文与掩码）
        String appKey = "ak_" + randomToken(18);
        String appSecret = "sk_" + randomToken(32);
        AiAgentCaller caller = new AiAgentCaller();
        caller.setCallerCode(code);
        caller.setCallerName(bo.getCallerName() == null ? null : bo.getCallerName().trim());
        caller.setAppKey(appKey);
        caller.setSecretCiphertext("");
        caller.setSecretHint("");
        caller.setAllowedIps(normalizeIps(bo.getAllowedIps()));
        caller.setRateLimitQps(bo.getRateLimitQps());
        caller.setConcurrencyLimit(bo.getConcurrencyLimit());
        caller.setStatus(StringUtils.isBlank(bo.getStatus()) ? "0" : bo.getStatus());
        caller.setRemark(bo.getRemark());
        caller.setDelFlag("0");
        try {
            baseMapper.insert(caller);
        } catch (DuplicateKeyException e) {
            throw new ServiceException("调用方编码或 AppKey 已存在，请重试");
        }
        // 2. 用生成的 callerId 作为 AAD 加密后回写（同事务）
        String cipher = credentialCipher.encrypt(caller.getCallerId(), appSecret);
        AiAgentCaller update = new AiAgentCaller();
        update.setCallerId(caller.getCallerId());
        update.setSecretCiphertext(cipher);
        update.setSecretHint(secretHint(appSecret));
        baseMapper.updateById(update);
        return secretVo(caller, appSecret);
    }

    /**
     * 修改调用方基础信息（不改密钥与授权）
     *
     * @param bo 调用方信息
     */
    @Override
    public void updateByBo(AiAgentCallerBo bo) {
        if (bo == null || bo.getCallerId() == null) {
            throw new ServiceException("调用方ID不能为空");
        }
        AiAgentCaller existing = requireCaller(bo.getCallerId());
        if (bo.getCallerCode() != null && !Objects.equals(bo.getCallerCode(), existing.getCallerCode())) {
            throw new ServiceException("调用方编码创建后不可修改");
        }
        String status = existing.getStatus();
        if (StringUtils.isNotBlank(bo.getStatus())) {
            if (!"0".equals(bo.getStatus()) && !"1".equals(bo.getStatus())) {
                throw new ServiceException("状态只能为 0（启用）或 1（停用）");
            }
            status = bo.getStatus();
        }
        // 使用 UpdateWrapper 显式 set，允许将 IP 白名单 / 限流值 / 备注清空为 NULL（updateById 会忽略 null）
        LambdaUpdateWrapper<AiAgentCaller> update = Wrappers.<AiAgentCaller>lambdaUpdate()
            .eq(AiAgentCaller::getCallerId, existing.getCallerId())
            .set(AiAgentCaller::getCallerName, bo.getCallerName() == null ? null : bo.getCallerName().trim())
            .set(AiAgentCaller::getAllowedIps, normalizeIps(bo.getAllowedIps()))
            .set(AiAgentCaller::getRateLimitQps, bo.getRateLimitQps())
            .set(AiAgentCaller::getConcurrencyLimit, bo.getConcurrencyLimit())
            .set(AiAgentCaller::getStatus, status)
            .set(AiAgentCaller::getRemark, bo.getRemark())
            .set(AiAgentCaller::getUpdateBy, LoginHelper.getUserId())
            .set(AiAgentCaller::getUpdateTime, new Date());
        baseMapper.update(null, update);
    }

    /**
     * 重置签名密钥（旧密钥立即失效，一次性返回新密钥）
     *
     * @param callerId 调用方ID
     * @return 一次性密钥信息
     */
    @Override
    public AiAgentCallerSecretVo resetSecret(Long callerId) {
        AiAgentCaller caller = requireCaller(callerId);
        String appSecret = "sk_" + randomToken(32);
        String cipher = credentialCipher.encrypt(callerId, appSecret);
        AiAgentCaller update = new AiAgentCaller();
        update.setCallerId(callerId);
        update.setSecretCiphertext(cipher);
        update.setSecretHint(secretHint(appSecret));
        baseMapper.updateById(update);
        return secretVo(caller, appSecret);
    }

    /**
     * 整体替换调用方可调用的智能体授权
     *
     * @param bo 调用方ID与智能体ID列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAgents(AiAgentCallerAgentBo bo) {
        if (bo == null || bo.getCallerId() == null) {
            throw new ServiceException("调用方ID不能为空");
        }
        requireCaller(bo.getCallerId());
        Set<Long> agentIds = new LinkedHashSet<>();
        if (bo.getAgentIds() != null) {
            for (Long id : bo.getAgentIds()) {
                if (id != null) {
                    agentIds.add(id);
                }
            }
        }
        if (!agentIds.isEmpty()) {
            List<AiAgent> agents = agentMapper.selectList(Wrappers.<AiAgent>lambdaQuery().in(AiAgent::getAgentId, agentIds));
            if (agents.size() != agentIds.size()) {
                throw new ServiceException("存在不存在的智能体ID");
            }
        }
        callerAgentMapper.delete(Wrappers.<AiAgentCallerAgent>lambdaQuery().eq(AiAgentCallerAgent::getCallerId, bo.getCallerId()));
        for (Long agentId : agentIds) {
            AiAgentCallerAgent relation = new AiAgentCallerAgent();
            relation.setCallerId(bo.getCallerId());
            relation.setAgentId(agentId);
            callerAgentMapper.insert(relation);
        }
    }

    /**
     * 删除调用方（已产生调用记录的仅允许停用）
     *
     * @param callerId 调用方ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long callerId) {
        requireCaller(callerId);
        Long runs = runMapper.selectCount(Wrappers.<AiAgentRun>lambdaQuery().eq(AiAgentRun::getCallerId, callerId));
        if (runs != null && runs > 0) {
            throw new ServiceException("该调用方已产生调用记录，只能停用，不能删除");
        }
        callerAgentMapper.delete(Wrappers.<AiAgentCallerAgent>lambdaQuery().eq(AiAgentCallerAgent::getCallerId, callerId));
        baseMapper.deleteById(callerId);
    }

    /**
     * 按 AppKey 查询调用方
     *
     * @param appKey AppKey
     * @return 调用方实体；不存在返回 null
     */
    @Override
    public AiAgentCaller getByAppKey(String appKey) {
        if (StringUtils.isBlank(appKey)) {
            return null;
        }
        return baseMapper.selectOne(Wrappers.<AiAgentCaller>lambdaQuery().eq(AiAgentCaller::getAppKey, appKey.trim()));
    }

    /**
     * 判断调用方是否已被授权调用指定智能体
     *
     * @param callerId 调用方ID
     * @param agentId  智能体ID
     * @return 是否已授权
     */
    @Override
    public boolean isAgentGranted(Long callerId, Long agentId) {
        if (callerId == null || agentId == null) {
            return false;
        }
        Long count = callerAgentMapper.selectCount(Wrappers.<AiAgentCallerAgent>lambdaQuery()
            .eq(AiAgentCallerAgent::getCallerId, callerId)
            .eq(AiAgentCallerAgent::getAgentId, agentId));
        return count != null && count > 0;
    }

    /**
     * 读取未删除的调用方
     *
     * @param callerId 调用方ID
     * @return 调用方实体
     */
    private AiAgentCaller requireCaller(Long callerId) {
        AiAgentCaller caller = callerId == null ? null : baseMapper.selectById(callerId);
        if (caller == null) {
            throw new ServiceException("调用方不存在或已删除");
        }
        return caller;
    }

    /**
     * 调用方实体转 VO（补授权智能体）
     *
     * @param caller 调用方实体
     * @return VO
     */
    private AiAgentCallerVo toVo(AiAgentCaller caller) {
        AiAgentCallerVo vo = new AiAgentCallerVo();
        BeanUtils.copyProperties(caller, vo);
        List<AiAgentCallerAgent> relations = callerAgentMapper.selectList(Wrappers.<AiAgentCallerAgent>lambdaQuery()
            .eq(AiAgentCallerAgent::getCallerId, caller.getCallerId()));
        List<Long> agentIds = new ArrayList<>();
        for (AiAgentCallerAgent relation : relations) {
            agentIds.add(relation.getAgentId());
        }
        vo.setAgentIds(agentIds);
        List<String> names = new ArrayList<>();
        if (!agentIds.isEmpty()) {
            List<AiAgent> agents = agentMapper.selectList(Wrappers.<AiAgent>lambdaQuery().in(AiAgent::getAgentId, agentIds));
            for (AiAgent agent : agents) {
                names.add(agent.getAgentName());
            }
        }
        vo.setAgentNames(names);
        return vo;
    }

    /**
     * 构造一次性密钥返回对象
     *
     * @param caller    调用方
     * @param appSecret 明文密钥
     * @return 一次性密钥 VO
     */
    private AiAgentCallerSecretVo secretVo(AiAgentCaller caller, String appSecret) {
        return new AiAgentCallerSecretVo(caller.getCallerId(), caller.getCallerCode(), caller.getCallerName(),
            caller.getAppKey(), appSecret, secretHint(appSecret));
    }

    /**
     * 密钥掩码（仅末4位）
     *
     * @param secret 明文
     * @return 掩码
     */
    private String secretHint(String secret) {
        return secret == null || secret.length() <= 4 ? "****" : "****" + secret.substring(secret.length() - 4);
    }

    /**
     * 规范化 IP 白名单（去空格、去掉多余逗号）
     *
     * @param ips 原始白名单
     * @return 规范化后的字符串；为空返回 null
     */
    private String normalizeIps(String ips) {
        if (StringUtils.isBlank(ips)) {
            return null;
        }
        List<String> values = new ArrayList<>();
        for (String ip : ips.split(",")) {
            String trimmed = ip.trim();
            if (!trimmed.isEmpty() && !values.contains(trimmed)) {
                values.add(trimmed);
            }
        }
        return values.isEmpty() ? null : String.join(",", values);
    }

    /**
     * 生成 URL 安全随机串
     *
     * @param bytes 字节数
     * @return 随机串
     */
    private String randomToken(int bytes) {
        byte[] buffer = new byte[bytes];
        SECURE_RANDOM.nextBytes(buffer);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
    }
}
