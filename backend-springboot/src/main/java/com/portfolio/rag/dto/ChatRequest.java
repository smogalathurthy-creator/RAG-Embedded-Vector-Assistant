package com.portfolio.rag.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Chat request.
 *
 * @param sessionId client generated conversation id
 * @param question  user question
 */
public record ChatRequest(
        @Schema(example = "123")
        @NotBlank @Size(max = 64) @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "must be alphanumeric, '-' or '_'")
        String sessionId,
        @Schema(example = "What are PTO policies?")
        @NotBlank @Size(max = 2000) String question) {
}
