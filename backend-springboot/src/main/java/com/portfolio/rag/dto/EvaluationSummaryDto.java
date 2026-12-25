package com.portfolio.rag.dto;

import java.time.Instant;
import java.util.List;

/** Aggregated metrics for an evaluation run. */
public record EvaluationSummaryDto(
        String runId,
        int totalCases,
        double avgFaithfulness,
        double avgRelevance,
        double avgContextPrecision,
        double avgContextRecall,
        double overallScore,
        long avgLatencyMs,
        Instant completedAt,
        List<EvaluationResultDto> results) {
}
