package cn.axdxa.biz.ai.agent.memory;

import cn.axdxa.biz.ai.agent.domain.AiAgent;
import cn.axdxa.biz.ai.agent.domain.AiAgentMemory;
import cn.axdxa.biz.ai.agent.domain.dto.AgentConfigDTO;
import cn.axdxa.biz.ai.agent.session.AgentSessionManager;
import cn.axdxa.biz.ai.agent.session.AiAgentMemoryService;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.json.utils.JsonUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * 智能体长期记忆工具工厂（参考 AutoMemoryTools 的 6 个记忆操作 + memory_search）
 *
 * <p>所有工具实例都绑定当前调用的 scopeHash / agent / run；模型只传 key 与内容，不能指定 userId
 * 或 callerId，隔离由服务端上下文强制。存储落 biz_ai_agent_memory；向量检索就绪后 memory_search
 * 可升级为混合检索。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Component
@RequiredArgsConstructor
public class AiAgentMemoryToolFactory {

    /** 允许的记忆类型（借鉴 AutoMemoryTools） */
    private static final Set<String> MEMORY_TYPES = Set.of("user", "feedback", "project", "reference");

    /** 记忆 key 格式（只允许小写字母、数字、下划线、中划线与斜杠，禁止路径穿越） */
    private static final Pattern MEMORY_KEY = Pattern.compile("^[a-z0-9][a-z0-9_/-]{0,99}$");

    /** 长期记忆服务 */
    private final AiAgentMemoryService memoryService;

    /**
     * 构建当前调用的记忆工具上下文
     *
     * @param scope   身份 scope（长期记忆 scope）
     * @param agent   智能体
     * @param runId   运行记录ID
     * @param config  长期记忆配置
     * @return 工具上下文
     */
    public MemoryToolContext context(AgentSessionManager.AgentScope scope, AiAgent agent, Long runId,
                                     AgentConfigDTO.MemoryConfig config) {
        return new MemoryToolContext(AgentSessionManager.sha256Hex(scope.longTermScope()),
            agent.getAgentId(), agent.getAgentCode(), scope.callerType().getCode(), scope.callerIdentity(),
            scope.userType(), scope.userId(), runId, config);
    }

    /**
     * 为本次调用创建 memory_* 工具回调
     *
     * @param ctx 工具上下文
     * @return 工具回调列表
     */
    public List<ToolCallback> create(MemoryToolContext ctx) {
        List<ToolCallback> tools = new ArrayList<>();
        tools.add(tool("memory_view", "查看某条长期记忆（传 key）或列出当前用户的记忆索引（不传 key）。只读当前用户 scope 内记忆。",
            """
            {"type":"object","properties":{"key":{"type":"string","description":"记忆 key；不传则返回索引列表"}},"additionalProperties":false}
            """, args -> view(ctx, args)));
        tools.add(tool("memory_create", "创建一条长期记忆（键值）。只保存跨会话有价值的事实（用户偏好、反馈、项目决策、外部引用），不要保存临时任务细节。",
            """
            {"type":"object","properties":{"key":{"type":"string"},"type":{"type":"string","enum":["user","feedback","project","reference"]},"name":{"type":"string","description":"短标题"},"description":{"type":"string","description":"一句话描述，用于索引判断相关性"},"content":{"type":"string","description":"Markdown 正文"}},"required":["key","type","name","description","content"],"additionalProperties":false}
            """, args -> create(ctx, args)));
        tools.add(tool("memory_str_replace", "在已有记忆正文中把 oldStr 精确替换为 newStr（oldStr 必须恰好出现一次）；newStr 为空字符串表示删除。",
            """
            {"type":"object","properties":{"key":{"type":"string"},"oldStr":{"type":"string"},"newStr":{"type":"string"}},"required":["key","oldStr","newStr"],"additionalProperties":false}
            """, args -> replace(ctx, args)));
        tools.add(tool("memory_insert", "在已有记忆正文的第 insertLine 行之后插入文本（0 表示第一行之前，内容总行数表示追加到末尾）。",
            """
            {"type":"object","properties":{"key":{"type":"string"},"insertLine":{"type":"integer","minimum":0},"insertText":{"type":"string"}},"required":["key","insertLine","insertText"],"additionalProperties":false}
            """, args -> insert(ctx, args)));
        tools.add(tool("memory_delete", "删除当前用户 scope 内的一条长期记忆（物理删除，释放 key）。",
            """
            {"type":"object","properties":{"key":{"type":"string"}},"required":["key"],"additionalProperties":false}
            """, args -> delete(ctx, args)));
        tools.add(tool("memory_rename", "重命名当前用户 scope 内的一条长期记忆 key（不修改内容）。",
            """
            {"type":"object","properties":{"oldKey":{"type":"string"},"newKey":{"type":"string"}},"required":["oldKey","newKey"],"additionalProperties":false}
            """, args -> rename(ctx, args)));
        tools.add(tool("memory_search", "按关键字搜索当前用户的长期记忆（名称/描述/正文），返回最相关的若干条；向量检索就绪前使用关键字匹配。",
            """
            {"type":"object","properties":{"query":{"type":"string"},"limit":{"type":"integer","minimum":1,"maximum":20}},"required":["query"],"additionalProperties":false}
            """, args -> search(ctx, args)));
        return tools;
    }

    /**
     * 生成注入系统提示词的长记忆索引（name + description，最多 50 条）
     *
     * @param ctx 工具上下文
     * @return 索引文本；没有记忆返回空字符串
     */
    public String renderIndex(MemoryToolContext ctx) {
        List<AiAgentMemory> list = memoryService.list(ctx.scopeHash(), null, 50);
        if (list.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (AiAgentMemory m : list) {
            sb.append("- [").append(m.getMemoryType()).append("] ").append(m.getMemoryKey()).append(" — ")
                .append(m.getDescription()).append('\n');
        }
        return sb.toString();
    }

    /**
     * 查看记忆
     *
     * @param ctx  工具上下文
     * @param args 参数
     * @return JSON 结果
     */
    private String view(MemoryToolContext ctx, Map<String, Object> args) {
        try {
            String key = str(args, "key");
            if (StringUtils.isBlank(key)) {
                List<AiAgentMemory> list = memoryService.list(ctx.scopeHash(), null, 50);
                List<Map<String, Object>> index = new ArrayList<>();
                for (AiAgentMemory m : list) {
                    index.add(indexItem(m));
                }
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("success", true);
                data.put("count", index.size());
                data.put("index", index);
                return JsonUtils.toJsonString(data);
            }
            AiAgentMemory memory = memoryService.get(ctx.scopeHash(), key);
            if (memory == null) {
                return error("记忆不存在或已过期：" + key);
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("success", true);
            data.put("memory", fullItem(memory));
            return JsonUtils.toJsonString(data);
        } catch (Exception e) {
            return error("读取记忆失败");
        }
    }

    /**
     * 创建记忆
     *
     * @param ctx  工具上下文
     * @param args 参数
     * @return JSON 结果
     */
    private String create(MemoryToolContext ctx, Map<String, Object> args) {
        String key = str(args, "key");
        String type = str(args, "type");
        String name = str(args, "name");
        String description = str(args, "description");
        String content = str(args, "content");
        String invalid = validateKey(key);
        if (invalid != null) {
            return error(invalid);
        }
        if (type == null || !MEMORY_TYPES.contains(type)) {
            return error("type 只允许 user / feedback / project / reference");
        }
        if (StringUtils.isBlank(name) || name.length() > 150) {
            return error("name 必填且不超过 150 字");
        }
        if (StringUtils.isBlank(description) || description.length() > 300) {
            return error("description 必填且不超过 300 字");
        }
        if (content == null) {
            return error("content 必填");
        }
        int maxChars = ctx.config().getMaxEntryChars() == null ? 10000 : ctx.config().getMaxEntryChars();
        if (content.length() > maxChars) {
            return error("content 超过单条最大长度 " + maxChars + "，请压缩或拆成多条记忆");
        }
        long maxEntries = ctx.config().getMaxEntries() == null ? 200 : ctx.config().getMaxEntries();
        if (memoryService.count(ctx.scopeHash()) >= maxEntries) {
            return error("长期记忆条数已达上限 " + maxEntries + "，请先删除或合并旧记忆");
        }
        int ttlDays = ctx.config().getTtlDays() == null ? 90 : ctx.config().getTtlDays();
        AiAgentMemory memory = new AiAgentMemory();
        memory.setAgentId(ctx.agentId());
        memory.setAgentCode(ctx.agentCode());
        memory.setScopeHash(ctx.scopeHash());
        memory.setCallerType(ctx.callerType());
        memory.setCallerIdentity(ctx.callerIdentity());
        memory.setUserType(ctx.userType());
        memory.setUserId(ctx.userId());
        memory.setMemoryType(type);
        memory.setMemoryKey(key);
        memory.setName(name);
        memory.setDescription(description);
        memory.setContent(content);
        memory.setSourceRunId(ctx.sourceRunId());
        memory.setTtlAt(new Date(System.currentTimeMillis() + ttlDays * 24L * 3600L * 1000L));
        try {
            memoryService.insert(memory);
            return ok("已创建记忆 " + key);
        } catch (DuplicateKeyException e) {
            return error("记忆 key 已存在：" + key + "，请用 memory_str_replace / memory_insert 更新，或换一个 key");
        } catch (Exception e) {
            return error("创建记忆失败");
        }
    }

    /**
     * 精确替换
     *
     * @param ctx  工具上下文
     * @param args 参数
     * @return JSON 结果
     */
    private String replace(MemoryToolContext ctx, Map<String, Object> args) {
        String key = str(args, "key");
        String oldStr = str(args, "oldStr");
        String newStr = str(args, "newStr");
        if (StringUtils.isBlank(key) || StringUtils.isEmpty(oldStr)) {
            return error("key 与 oldStr 必填");
        }
        if (newStr == null) {
            newStr = "";
        }
        AiAgentMemory memory = memoryService.get(ctx.scopeHash(), key);
        if (memory == null) {
            return error("记忆不存在或已过期：" + key);
        }
        String content = memory.getContent() == null ? "" : memory.getContent();
        int first = content.indexOf(oldStr);
        if (first < 0) {
            return error("oldStr 在记忆正文中未找到");
        }
        if (content.indexOf(oldStr, first + 1) >= 0) {
            return error("oldStr 出现多次，请提供唯一片段");
        }
        String updated = content.substring(0, first) + newStr + content.substring(first + oldStr.length());
        int maxChars = ctx.config().getMaxEntryChars() == null ? 10000 : ctx.config().getMaxEntryChars();
        if (updated.length() > maxChars) {
            return error("修改后正文超过单条最大长度 " + maxChars);
        }
        AiAgentMemory patch = new AiAgentMemory();
        patch.setMemoryId(memory.getMemoryId());
        patch.setContent(updated);
        memoryService.update(patch);
        return ok("已更新记忆 " + key);
    }

    /**
     * 按行插入
     *
     * @param ctx  工具上下文
     * @param args 参数
     * @return JSON 结果
     */
    private String insert(MemoryToolContext ctx, Map<String, Object> args) {
        String key = str(args, "key");
        String insertText = str(args, "insertText");
        Integer line = intVal(args, "insertLine");
        if (StringUtils.isBlank(key) || line == null) {
            return error("key 与 insertLine 必填");
        }
        AiAgentMemory memory = memoryService.get(ctx.scopeHash(), key);
        if (memory == null) {
            return error("记忆不存在或已过期：" + key);
        }
        String[] lines = (memory.getContent() == null ? "" : memory.getContent()).split("\n", -1);
        int pos = Math.max(0, Math.min(line, lines.length));
        List<String> newLines = new ArrayList<>(List.of(lines));
        newLines.add(pos, insertText == null ? "" : insertText);
        String updated = String.join("\n", newLines);
        int maxChars = ctx.config().getMaxEntryChars() == null ? 10000 : ctx.config().getMaxEntryChars();
        if (updated.length() > maxChars) {
            return error("修改后正文超过单条最大长度 " + maxChars);
        }
        AiAgentMemory patch = new AiAgentMemory();
        patch.setMemoryId(memory.getMemoryId());
        patch.setContent(updated);
        memoryService.update(patch);
        return ok("已向记忆 " + key + " 插入内容");
    }

    /**
     * 删除记忆
     *
     * @param ctx  工具上下文
     * @param args 参数
     * @return JSON 结果
     */
    private String delete(MemoryToolContext ctx, Map<String, Object> args) {
        String key = str(args, "key");
        if (StringUtils.isBlank(key)) {
            return error("key 必填");
        }
        int deleted = memoryService.delete(ctx.scopeHash(), key);
        return deleted > 0 ? ok("已删除记忆 " + key) : error("记忆不存在：" + key);
    }

    /**
     * 重命名 key
     *
     * @param ctx  工具上下文
     * @param args 参数
     * @return JSON 结果
     */
    private String rename(MemoryToolContext ctx, Map<String, Object> args) {
        String oldKey = str(args, "oldKey");
        String newKey = str(args, "newKey");
        String invalid = validateKey(newKey);
        if (StringUtils.isBlank(oldKey)) {
            return error("oldKey 必填");
        }
        if (invalid != null) {
            return error(invalid);
        }
        if (memoryService.get(ctx.scopeHash(), newKey) != null) {
            return error("新 key 已存在：" + newKey);
        }
        try {
            int rows = memoryService.rename(ctx.scopeHash(), oldKey, newKey);
            return rows > 0 ? ok("已重命名记忆 " + oldKey + " → " + newKey) : error("记忆不存在：" + oldKey);
        } catch (DuplicateKeyException e) {
            return error("新 key 已存在：" + newKey);
        }
    }

    /**
     * 关键字搜索
     *
     * @param ctx  工具上下文
     * @param args 参数
     * @return JSON 结果
     */
    private String search(MemoryToolContext ctx, Map<String, Object> args) {
        String query = str(args, "query");
        if (StringUtils.isBlank(query)) {
            return error("query 必填");
        }
        Integer limit = intVal(args, "limit");
        int size = limit == null ? (ctx.config().getTopK() == null ? 5 : ctx.config().getTopK()) : limit;
        size = Math.max(1, Math.min(size, 50));
        List<AiAgentMemory> list = memoryService.list(ctx.scopeHash(), query, size);
        List<Map<String, Object>> results = new ArrayList<>();
        for (AiAgentMemory m : list) {
            Map<String, Object> item = indexItem(m);
            String snippet = m.getContent() == null ? "" : m.getContent();
            if (snippet.length() > 300) {
                snippet = snippet.substring(0, 300) + "…";
            }
            item.put("snippet", snippet);
            results.add(item);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("success", true);
        data.put("count", results.size());
        data.put("results", results);
        return JsonUtils.toJsonString(data);
    }

    /**
     * 构造索引项
     *
     * @param m 记忆
     * @return 索引项
     */
    private Map<String, Object> indexItem(AiAgentMemory m) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", m.getMemoryKey());
        item.put("type", m.getMemoryType());
        item.put("name", m.getName());
        item.put("description", m.getDescription());
        return item;
    }

    /**
     * 构造记忆详情项
     *
     * @param m 记忆
     * @return 详情项
     */
    private Map<String, Object> fullItem(AiAgentMemory m) {
        Map<String, Object> item = indexItem(m);
        item.put("content", m.getContent());
        return item;
    }

    /**
     * 校验记忆 key
     *
     * @param key key
     * @return 错误信息；合法返回 null
     */
    private String validateKey(String key) {
        if (StringUtils.isBlank(key)) {
            return "key 必填";
        }
        if (key.contains("..") || !MEMORY_KEY.matcher(key).matches()) {
            return "key 不合法：需为 1~100 位小写字母、数字、下划线、中划线或斜杠，且不能包含 ..";
        }
        return null;
    }

    /**
     * 成功结果
     *
     * @param message 提示
     * @return JSON
     */
    private String ok(String message) {
        return JsonUtils.toJsonString(Map.of("success", true, "message", message));
    }

    /**
     * 错误结果
     *
     * @param message 提示
     * @return JSON
     */
    private String error(String message) {
        return JsonUtils.toJsonString(Map.of("success", false, "error", message == null ? "操作失败" : message));
    }

    /**
     * 构造一个 FunctionToolCallback
     *
     * @param name       工具名
     * @param description 工具描述
     * @param schema     输入 JSON Schema
     * @param fn         执行函数
     * @return ToolCallback
     */
    private ToolCallback tool(String name, String description, String schema, Function<Map<String, Object>, String> fn) {
        return FunctionToolCallback.builder(name, fn)
            .description(description)
            .inputSchema(schema)
            .inputType(new ParameterizedTypeReference<Map<String, Object>>() {
            }.getType())
            .build();
    }

    /**
     * 读取字符串参数
     *
     * @param args 参数
     * @param name 参数名
     * @return 值（缺失返回 null）
     */
    private String str(Map<String, Object> args, String name) {
        Object v = args == null ? null : args.get(name);
        return v == null ? null : String.valueOf(v);
    }

    /**
     * 读取整型参数
     *
     * @param args 参数
     * @param name 参数名
     * @return 值（缺失/非法返回 null）
     */
    private Integer intVal(Map<String, Object> args, String name) {
        Object v = args == null ? null : args.get(name);
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return v == null ? null : Integer.parseInt(String.valueOf(v));
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 记忆工具上下文
     *
     * @param scopeHash      长期记忆 scope 的 sha256
     * @param agentId        智能体ID
     * @param agentCode      智能体编码
     * @param callerType     调用来源
     * @param callerIdentity 调用方维度
     * @param userType       最终用户类型
     * @param userId         最终用户标识
     * @param sourceRunId    写入来源运行记录ID
     * @param config         长期记忆配置
     */
    public record MemoryToolContext(String scopeHash, Long agentId, String agentCode, String callerType,
                                    String callerIdentity, String userType, String userId, Long sourceRunId,
                                    AgentConfigDTO.MemoryConfig config) {
    }
}
