package com.portfolio.rag.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Evaluation run request. When {@code cases} is empty the bundled dataset
 * ({@code evaluation-test-data.json}) is used.
 *
 * @param cases       optional custom test cases
 * @param useLlmJudge override for LLM-as-judge scoring (null = configured default)
 */
public record EvaluationRunRequest(@Valid @Size(max = 100) List<EvaluationCaseDto> cases, Boolean useLlmJudge) {
}
