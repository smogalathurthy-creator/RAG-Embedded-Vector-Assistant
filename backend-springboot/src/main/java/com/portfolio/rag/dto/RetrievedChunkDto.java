package com.portfolio.rag.dto;

/**
 * A retrieved chunk with its individual and combined scores.
 */
public record RetrievedChunkDto(
        String chunkId,
        String documentId,
        String sourceDocument,
        int pageNumber,
        String chunkText,
        double vectorScore,
        double keywordScore,
        double score) {
}
