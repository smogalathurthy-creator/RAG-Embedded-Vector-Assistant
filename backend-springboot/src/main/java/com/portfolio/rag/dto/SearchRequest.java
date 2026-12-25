package com.portfolio.rag.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Retrieval request.
 *
 * @param query       natural language query
 * @param topK        number of chunks to return (defaults to rag.retrieval.top-k)
 * @param mode        VECTOR, KEYWORD or HYBRID (default)
 * @param documentIds optional restriction to specific documents
 */
public record SearchRequest(
        @Schema(example = "How many PTO days do employees get?")
        @NotBlank @Size(max = 2000) String query,
        @Min(1) @Max(50) Integer topK,
        SearchMode mode,
        @Size(max = 50) List<String> documentIds) {

    /** @return effective mode */
    public SearchMode effectiveMode() {
        return mode == null ? SearchMode.HYBRID : mode;
    }
}
