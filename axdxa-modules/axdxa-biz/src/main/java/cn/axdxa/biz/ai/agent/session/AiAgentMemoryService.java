package cn.axdxa.biz.ai.agent.session;

import cn.axdxa.biz.ai.agent.domain.AiAgentMemory;
import cn.axdxa.biz.ai.agent.mapper.AiAgentMemoryMapper;
import cn.axdxa.common.core.utils.StringUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

/**
 * AI 智能体长期记忆数据库服务（biz_ai_agent_memory，scope 强隔离）
 *
 * <p>所有读写都要求 scopeHash；关键字检索使用 name / description / content 的 LIKE（方言一致）。
 * 过期记忆（ttl_at 非空且已过期）不再返回，由清理任务物理删除。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@RequiredArgsConstructor
@Service
public class AiAgentMemoryService {

    /** 长期记忆 Mapper */
    private final AiAgentMemoryMapper memoryMapper;

    /**
     * 按 scope 列出 / 关键字检索未过期记忆
     *
     * @param scopeHash 长期记忆 scope 的 sha256
     * @param keyword   关键字（空则列出最近更新的）
     * @param limit     条数上限
     * @return 记忆列表（按更新时间倒序）
     */
    public List<AiAgentMemory> list(String scopeHash, String keyword, int limit) {
        int size = Math.max(1, Math.min(limit, 50));
        Date now = new Date();
        var wrapper = Wrappers.<AiAgentMemory>lambdaQuery()
            .eq(AiAgentMemory::getScopeHash, scopeHash)
            .and(w -> w.isNull(AiAgentMemory::getTtlAt).or().gt(AiAgentMemory::getTtlAt, now));
        if (StringUtils.isNotBlank(keyword)) {
            String k = keyword.trim();
            wrapper.and(w -> w.like(AiAgentMemory::getName, k)
                .or().like(AiAgentMemory::getDescription, k)
                .or().like(AiAgentMemory::getContent, k));
        }
        wrapper.orderByDesc(AiAgentMemory::getUpdateTime).orderByDesc(AiAgentMemory::getCreateTime)
            .last("limit " + size);
        return memoryMapper.selectList(wrapper);
    }

    /**
     * 按 scope + key 读取单条未过期记忆
     *
     * @param scopeHash 长期记忆 scope 的 sha256
     * @param memoryKey 记忆 key
     * @return 记忆；不存在或已过期返回 null
     */
    public AiAgentMemory get(String scopeHash, String memoryKey) {
        Date now = new Date();
        return memoryMapper.selectOne(Wrappers.<AiAgentMemory>lambdaQuery()
            .eq(AiAgentMemory::getScopeHash, scopeHash)
            .eq(AiAgentMemory::getMemoryKey, memoryKey)
            .and(w -> w.isNull(AiAgentMemory::getTtlAt).or().gt(AiAgentMemory::getTtlAt, now))
            .last("limit 1"));
    }

    /**
     * 统计 scope 下的有效记忆条数
     *
     * @param scopeHash 长期记忆 scope 的 sha256
     * @return 条数
     */
    public long count(String scopeHash) {
        Date now = new Date();
        Long count = memoryMapper.selectCount(Wrappers.<AiAgentMemory>lambdaQuery()
            .eq(AiAgentMemory::getScopeHash, scopeHash)
            .and(w -> w.isNull(AiAgentMemory::getTtlAt).or().gt(AiAgentMemory::getTtlAt, now)));
        return count == null ? 0L : count;
    }

    /**
     * 插入记忆（key 冲突由唯一索引抛出 DuplicateKeyException）
     *
     * @param memory 记忆实体
     */
    public void insert(AiAgentMemory memory) {
        memoryMapper.insert(memory);
    }

    /**
     * 更新记忆内容 / 描述 / 标题 / 类型 / TTL
     *
     * @param memory 含主键与待更新字段的实体
     */
    public void update(AiAgentMemory memory) {
        memoryMapper.updateById(memory);
    }

    /**
     * 删除记忆（物理删除，释放 key 以便重新创建）
     *
     * @param scopeHash 长期记忆 scope 的 sha256
     * @param memoryKey 记忆 key
     * @return 删除条数
     */
    public int delete(String scopeHash, String memoryKey) {
        return memoryMapper.delete(Wrappers.<AiAgentMemory>lambdaQuery()
            .eq(AiAgentMemory::getScopeHash, scopeHash)
            .eq(AiAgentMemory::getMemoryKey, memoryKey));
    }

    /**
     * 重命名记忆 key（仅当前 scope）
     *
     * @param scopeHash 长期记忆 scope 的 sha256
     * @param oldKey    旧 key
     * @param newKey    新 key
     * @return 更新条数
     */
    public int rename(String scopeHash, String oldKey, String newKey) {
        AiAgentMemory update = new AiAgentMemory();
        update.setMemoryKey(newKey);
        return memoryMapper.update(update, Wrappers.<AiAgentMemory>lambdaUpdate()
            .eq(AiAgentMemory::getScopeHash, scopeHash)
            .eq(AiAgentMemory::getMemoryKey, oldKey));
    }

    /**
     * 清理到期记忆（物理删除）
     *
     * @return 删除条数
     */
    public int deleteExpired() {
        return memoryMapper.delete(Wrappers.<AiAgentMemory>lambdaQuery()
            .isNotNull(AiAgentMemory::getTtlAt)
            .lt(AiAgentMemory::getTtlAt, new Date()));
    }
}
