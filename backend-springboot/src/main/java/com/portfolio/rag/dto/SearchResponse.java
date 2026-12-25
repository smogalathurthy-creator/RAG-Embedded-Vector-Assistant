package com.portfolio.rag.dto;

import java.util.List;

/**
 * Retrieval response. {@code scores[i]} is the final score of {@code retrievedChunks[i]}.
 */
public record SearchResponse(
        List<RetrievedChunkDto> retrievedChunks,
        List<Double> scores,
        SearchMode mode,
        long latencyMs) {
}
