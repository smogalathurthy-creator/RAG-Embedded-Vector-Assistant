package com.portfolio.rag.dto;

import java.util.List;

/**
 * Dashboard metrics.
 */
public record MetricsResponse(
        long questionCount,
        long uploadedDocuments,
        long totalChunks,
        double avgResponseTimeMs,
        TokenUsageDto tokenUsage,
        long embeddingRequests,
        long chatCompletions,
        long evaluationResults,
        List<UsageTrendPoint> trends) {
}
