package cn.axdxa.biz.ai.service;

import cn.axdxa.biz.ai.domain.dto.AiResolvedModel;

/**
 * AI 模型统一解析器（P2 调用层入口，P1 仅提供实现供后续接入）
 *
 * @author axdxa
 * @date 2026-12-22
 */
public interface IAiModelResolver {

    /**
     * 解析本轮实际使用的模型
     *
     * <p>解析顺序：显式指定的 modelCode &gt; 会话/Agent 绑定的 modelCode &gt; 场景默认模型。
     * 显式或绑定模型不可用时直接抛出 ServiceException，不自动降级到其他模型；
     * 仅当两者都为空时才使用场景默认模型，且默认模型不可用时同样抛出明确错误。</p>
     *
     * @param sceneCode          场景编码（仅支持 client_chat、agent 两个对话场景）
     * @param requestedModelCode 本轮显式指定的模型编码（可为空）
     * @param boundModelCode     会话/Agent 当前绑定的模型编码（可为空）
     * @return 解析后的可用模型（含供应商协议/地址/上游模型与能力、默认参数，不含任何密钥或密文）
     */
    AiResolvedModel resolve(String sceneCode, String requestedModelCode, String boundModelCode);
}
