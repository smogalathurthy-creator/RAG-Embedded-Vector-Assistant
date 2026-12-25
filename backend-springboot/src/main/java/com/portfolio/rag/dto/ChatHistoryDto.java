package com.portfolio.rag.dto;

import java.time.Instant;
import java.util.List;

/** One historical chat turn. */
public record ChatHistoryDto(
        String id,
        String sessionId,
        String question,
        String answer,
        List<CitationDto> citations,
        Instant timestamp,
        long responseTimeMs) {
}
