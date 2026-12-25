package com.portfolio.rag.service;

import com.portfolio.rag.config.AiConfig;
import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.exception.AiServiceException;
import com.portfolio.rag.model.UsageEventType;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.model.output.TokenUsage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Creates embeddings with the local, in-process all-MiniLM-L6-v2 model (384 dimensions) via LangChain4j.
 */
@Slf4j
@Service
public class EmbeddingService {

    private final EmbeddingModel embeddingModel;
    private final RagProperties ragProperties;
    private final UsageTrackingService usageTrackingService;

    /**
     * @param embeddingModel       local embedding model
     * @param ragProperties        RAG settings
     * @param usageTrackingService usage recorder
     */
    public EmbeddingService(EmbeddingModel embeddingModel, RagProperties ragProperties,
                            UsageTrackingService usageTrackingService) {
        this.embeddingModel = embeddingModel;
        this.ragProperties = ragProperties;
        this.usageTrackingService = usageTrackingService;
    }

    /**
     * Embeds a single text (used for queries).
     *
     * @param text text to embed
     * @return embedding vector
     */
    public List<Double> createEmbedding(String text) {
        return batchCreateEmbeddings(List.of(text)).getFirst();
    }

    /**
     * Embeds texts in batches of {@code rag.embedding.batch-size} to bound memory per inference call.
     *
     * @param texts texts to embed
     * @return vectors in the same order as {@code texts}
     */
    public List<List<Double>> batchCreateEmbeddings(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        int batchSize = ragProperties.embedding().batchSize();
        List<List<Double>> vectors = new ArrayList<>(texts.size());
        for (int start = 0; start < texts.size(); start += batchSize) {
            List<TextSegment> batch = texts.subList(start, Math.min(start + batchSize, texts.size()))
                    .stream().map(TextSegment::from).toList();
            long began = System.currentTimeMillis();
            Response<List<Embedding>> response;
            try {
                response = embeddingModel.embedAll(batch);
            } catch (RuntimeException ex) {
                log.error("Embedding request failed for batch starting at {}", start, ex);
                throw new AiServiceException("Embedding model failed", ex);
            }
            long latency = System.currentTimeMillis() - began;
            TokenUsage usage = response.tokenUsage();
            usageTrackingService.record(UsageEventType.EMBEDDING, AiConfig.EMBEDDING_MODEL_NAME,
                    usage == null || usage.inputTokenCount() == null ? 0 : usage.inputTokenCount(), 0, latency,
                    batch.size());
            for (Embedding embedding : response.content()) {
                vectors.add(toList(embedding.vector()));
            }
        }
        log.debug("Created {} embeddings", vectors.size());
        return vectors;
    }

    static List<Double> toList(float[] vector) {
        List<Double> list = new ArrayList<>(vector.length);
        for (float v : vector) {
            list.add((double) v);
        }
        return list;
    }
}
