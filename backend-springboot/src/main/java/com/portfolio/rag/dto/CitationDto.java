package com.portfolio.rag.dto;

/**
 * Source citation for a generated answer.
 */
public record CitationDto(
        String document,
        int page,
        String documentId,
        String chunkId,
        String snippet,
        double score) {
}
