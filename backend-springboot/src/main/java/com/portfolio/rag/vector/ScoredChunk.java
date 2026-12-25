package com.portfolio.rag.vector;

import com.portfolio.rag.model.DocumentChunkEntity;

/**
 * A chunk returned by retrieval along with its component scores.
 *
 * @param chunk        the chunk (embedding field is not loaded)
 * @param vectorScore  Atlas vectorSearchScore, (1 + cosine) / 2 in [0, 1]
 * @param keywordScore Atlas searchScore normalised to [0, 1] within the result set
 * @param score        final ranking score
 */
public record ScoredChunk(DocumentChunkEntity chunk, double vectorScore, double keywordScore, double score) {

    /**
     * @param chunk chunk
     * @param score vector score
     * @return vector-only result
     */
    public static ScoredChunk vector(DocumentChunkEntity chunk, double score) {
        return new ScoredChunk(chunk, score, 0d, score);
    }

    /**
     * @param chunk chunk
     * @param score keyword score
     * @return keyword-only result
     */
    public static ScoredChunk keyword(DocumentChunkEntity chunk, double score) {
        return new ScoredChunk(chunk, 0d, score, score);
    }
}
