package com.portfolio.rag.dto;

import java.util.List;

/**
 * Grounded answer with citations.
 */
public record ChatResponse(
        String answer,
        List<CitationDto> citations,
        String sessionId,
        long responseTimeMs,
        TokenUsageDto tokenUsage,
        boolean answeredFromContext) {
}
