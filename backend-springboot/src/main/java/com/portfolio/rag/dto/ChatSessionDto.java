package com.portfolio.rag.dto;

import java.time.Instant;

/** Summary of a chat session for the conversation list. */
public record ChatSessionDto(String sessionId, String title, long turns, Instant lastActivity) {
}
