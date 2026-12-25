package com.portfolio.rag.dto;

import com.portfolio.rag.model.DocumentStatus;

import java.time.Instant;

/**
 * Public view of an ingested document (file system path intentionally omitted).
 */
public record DocumentResponse(
        String id,
        String documentName,
        Instant uploadDate,
        String uploadedBy,
        String contentType,
        long sizeBytes,
        DocumentStatus status,
        int chunkCount,
        int pageCount,
        String errorMessage) {
}
