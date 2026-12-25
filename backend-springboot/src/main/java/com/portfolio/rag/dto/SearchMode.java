package com.portfolio.rag.dto;

/** Retrieval strategy. */
public enum SearchMode {
    /** Atlas Vector Search only. */
    VECTOR,
    /** Atlas Search (BM25) only. */
    KEYWORD,
    /** 0.7 x vector + 0.3 x keyword. */
    HYBRID
}
