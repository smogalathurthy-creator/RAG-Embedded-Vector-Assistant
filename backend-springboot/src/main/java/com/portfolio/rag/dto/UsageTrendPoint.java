package com.portfolio.rag.dto;

/** Daily usage aggregate (date is ISO yyyy-MM-dd, UTC). */
public record UsageTrendPoint(
        String date,
        long questions,
        long embeddingRequests,
        long chatTokens,
        long embeddingTokens,
        double avgResponseTimeMs) {
}
