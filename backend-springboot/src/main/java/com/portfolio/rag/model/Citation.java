package com.portfolio.rag.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Source reference persisted with chat history. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Citation {
    private String document;
    private int page;
    private String documentId;
    private String chunkId;
    private String snippet;
    private double score;
}
