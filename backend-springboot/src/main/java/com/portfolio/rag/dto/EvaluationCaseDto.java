package com.portfolio.rag.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * One evaluation test case.
 *
 * @param id              optional identifier
 * @param question        test question
 * @param expectedAnswer  ground truth answer
 * @param expectedSources optional expected source document names
 */
public record EvaluationCaseDto(
        String id,
        @NotBlank @Size(max = 2000) String question,
        @NotBlank @Size(max = 4000) String expectedAnswer,
        List<String> expectedSources) {
}
