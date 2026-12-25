package com.portfolio.rag.dto;

import java.time.Instant;
import java.util.List;

/** Per question evaluation result. */
public record EvaluationResultDto(
        String id,
        String runId,
        String testQuestion,
        String expectedAnswer,
        String generatedAnswer,
        double faithfulnessScore,
        double relevanceScore,
        double contextPrecision,
        double contextRecall,
        List<String> retrievedSources,
        long latencyMs,
        String judge,
        Instant timestamp) {
}
