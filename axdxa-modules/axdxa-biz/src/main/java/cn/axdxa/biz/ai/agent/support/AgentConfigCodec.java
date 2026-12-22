package cn.axdxa.biz.ai.agent.support;

import cn.axdxa.biz.ai.agent.domain.dto.AgentConfigDTO;
import cn.axdxa.common.json.utils.JsonUtils;

/**
 * 智能体配置快照 JSON 编解码工具
 *
 * @author axdxa
 * @date 2026-12-22
 */
public final class AgentConfigCodec {

    /**
     * 工具类私有构造
     */
    private AgentConfigCodec() {
        throw new UnsupportedOperationException("工具类不允许实例化");
    }

    /**
     * 序列化配置
     *
     * @param config 配置
     * @return JSON 字符串
     */
    public static String toJson(AgentConfigDTO config) {
        return JsonUtils.toJsonString(config);
    }

    /**
     * 反序列化配置（失败抛异常，用于运行时 / 校验）
     *
     * @param json JSON 字符串
     * @return 配置；输入为空返回 null
     */
    public static AgentConfigDTO fromJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        return JsonUtils.parseObject(json, AgentConfigDTO.class);
    }

    /**
     * 反序列化配置（失败返回 null，仅用于列表展示等非关键路径）
     *
     * @param json JSON 字符串
     * @return 配置或 null
     */
    public static AgentConfigDTO fromJsonOrNull(String json) {
        try {
            return fromJson(json);
        } catch (Exception e) {
            return null;
        }
    }
}
