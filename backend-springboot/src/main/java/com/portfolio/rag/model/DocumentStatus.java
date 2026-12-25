package com.portfolio.rag.model;

/** Lifecycle state of an uploaded document within the ingestion pipeline. */
public enum DocumentStatus {
    PROCESSING,
    READY,
    FAILED
}
