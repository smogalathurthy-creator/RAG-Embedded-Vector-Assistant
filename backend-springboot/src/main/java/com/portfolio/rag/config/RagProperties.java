package com.portfolio.rag.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Tunable RAG pipeline settings bound from {@code rag.*}.
 */
@Validated
@ConfigurationProperties(prefix = "rag")
public record RagProperties(
        @Valid @NotNull Storage storage,
        @Valid @NotNull Chunking chunking,
        @Valid @NotNull Embedding embedding,
        @Valid @NotNull Retrieval retrieval,
        @Valid @NotNull Atlas atlas,
        @Valid @NotNull Chat chat,
        @Valid @NotNull Evaluation evaluation) {

    /** Local / mounted file storage for original uploads. */
    public record Storage(@NotBlank String path, @NotEmpty List<String> allowedExtensions) { }

    /** Character based sliding-window chunking parameters. */
    public record Chunking(@Min(100) int chunkSize, @Min(0) int chunkOverlap) { }

    /** Embedding batch configuration. */
    public record Embedding(@Min(1) int batchSize) { }

    /**
     * Retrieval tuning.
     *
     * @param topK            chunks returned to the LLM
     * @param numCandidates   ANN candidates evaluated by Atlas ($vectorSearch numCandidates)
     * @param minScore        minimum hybrid score for a chunk to be used as RAG context
     * @param vectorWeight    hybrid weight for vector similarity (default 0.7)
     * @param keywordWeight   hybrid weight for keyword relevance (default 0.3)
     * @param fallbackEnabled compute similarity in-app when Atlas Search is unavailable
     */
    public record Retrieval(
            @Min(1) int topK,
            @Min(10) int numCandidates,
            @DecimalMin("0.0") @DecimalMax("1.0") double minScore,
            @DecimalMin("0.0") @DecimalMax("1.0") double vectorWeight,
            @DecimalMin("0.0") @DecimalMax("1.0") double keywordWeight,
            boolean fallbackEnabled) { }

    /** Atlas index names. */
    public record Atlas(@NotBlank String vectorIndexName, @NotBlank String searchIndexName,
                        boolean createIndexesOnStartup) { }

    /**
     * Conversation memory settings.
     *
     * @param memoryTurns  previous turns sent to the LLM
     * @param queryRewrite rewrite follow-up questions into standalone queries before retrieval
     */
    public record Chat(@Min(0) int memoryTurns, boolean queryRewrite) { }

    /** Evaluation framework settings. */
    public record Evaluation(@NotBlank String dataset, boolean useLlmJudge) { }
}
