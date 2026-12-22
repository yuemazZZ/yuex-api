package cn.axdxa.biz.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Milvus 向量库接入配置（默认关闭；P2-3b 向量检索阶段启用）
 *
 * <p>引入 Milvus 依赖（spring-ai-milvus-store 2.1.0）与配置占位，不在 Embedding 模型 / 向量库就绪前自动连接。
 * 启用条件：axdxa.ai.milvus.enabled=true，同时 Spring 容器必须存在 EmbeddingModel Bean（P2-3b 接入
 * OpenAiEmbeddingModel 后提供）。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Component
@ConfigurationProperties(prefix = "axdxa.ai.milvus")
public class AiMilvusProperties {

    /** 是否启用 Milvus（默认 false：只引入依赖，不连接、不建表） */
    private boolean enabled = false;

    /** Milvus 地址 */
    private String host = "localhost";

    /** Milvus 端口 */
    private int port = 19530;

    /** Milvus 数据库名 */
    private String databaseName = "default";

    /** 长期记忆集合名（P2-3b 使用） */
    private String collectionName = "biz_ai_agent_memory";

    /** 向量维度（必须与 Embedding 模型的 embeddingDimensions 一致；默认 1024，对应 text-embedding-v4 默认维度） */
    private int embeddingDimension = 1024;

    /** 相似度度量（COSINE / L2 / IP，对应 io.milvus.param.MetricType） */
    private String metricType = "COSINE";

    /** 索引类型（AUTOINDEX 适合入门；对应 io.milvus.param.IndexType） */
    private String indexType = "AUTOINDEX";

    /** 是否让 MilvusVectorStore 自动建集合（仅启用后生效） */
    private boolean initializeSchema = false;
}
