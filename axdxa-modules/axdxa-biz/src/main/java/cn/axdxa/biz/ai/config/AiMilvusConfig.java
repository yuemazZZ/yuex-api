package cn.axdxa.biz.ai.config;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.ConnectParam;
import io.milvus.param.IndexType;
import io.milvus.param.MetricType;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.milvus.MilvusVectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Milvus 向量库手动装配（仅在 axdxa.ai.milvus.enabled=true 时生效）
 *
 * <p>使用 spring-ai-milvus-store 模块而非 starter，避免未配置 EmbeddingModel / Milvus 时启动失败或自动连接。
 * 向量检索属于 P2-3b，当前保持 enabled=false；届时由 Embedding 网关注册 EmbeddingModel Bean 后启用。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Configuration
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "axdxa.ai.milvus", name = "enabled", havingValue = "true")
public class AiMilvusConfig {

    /** Milvus 接入配置 */
    private final AiMilvusProperties milvusProperties;

    /**
     * Milvus 服务客户端（仅 enabled=true 时创建）
     *
     * @return Milvus 客户端
     */
    @Bean
    public MilvusServiceClient milvusServiceClient() {
        return new MilvusServiceClient(ConnectParam.newBuilder()
            .withHost(milvusProperties.getHost())
            .withPort(milvusProperties.getPort())
            .withDatabaseName(milvusProperties.getDatabaseName())
            .build());
    }

    /**
     * Milvus 向量存储（需要 EmbeddingModel Bean；P2-3b 接入 Embedding 网关后提供）
     *
     * @param client         Milvus 客户端
     * @param embeddingModel Embedding 模型（P2-3b 提供）
     * @return 向量存储
     */
    @Bean
    public VectorStore milvusVectorStore(MilvusServiceClient client, ObjectProvider<EmbeddingModel> embeddingModel) {
        EmbeddingModel model = embeddingModel.getIfAvailable();
        if (model == null) {
            throw new IllegalStateException("启用 Milvus 前必须先提供 EmbeddingModel Bean（P2-3b 接入 Embedding 网关）");
        }
        return MilvusVectorStore.builder(client, model)
            .databaseName(milvusProperties.getDatabaseName())
            .collectionName(milvusProperties.getCollectionName())
            .embeddingDimension(milvusProperties.getEmbeddingDimension())
            .metricType(MetricType.valueOf(milvusProperties.getMetricType()))
            .indexType(IndexType.valueOf(milvusProperties.getIndexType()))
            .initializeSchema(milvusProperties.isInitializeSchema())
            .build();
    }
}
