package com.portfolio.rag.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * Result of evaluating one test question against the live RAG pipeline.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "evaluation_results")
public class EvaluationResultEntity {

    @Id
    private String id;

    @Indexed
    private String runId;

    private String testQuestion;

    private String expectedAnswer;

    private String generatedAnswer;

    private double faithfulnessScore;

    private double relevanceScore;

    private double contextPrecision;

    private double contextRecall;

    private List<String> retrievedSources;

    private long latencyMs;

    private String judge;

    @Indexed
    private Instant timestamp;
}
