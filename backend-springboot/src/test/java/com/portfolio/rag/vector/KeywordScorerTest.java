package com.portfolio.rag.vector;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class KeywordScorerTest {

    @Test
    void ranksDocumentsContainingQueryTermsHigher() {
        List<Double> scores = KeywordScorer.bm25("PTO days",
                List.of("Employees receive 15 PTO days annually.", "Passwords must be 14 characters.", "PTO requests"));
        assertThat(scores.get(0)).isGreaterThan(scores.get(2));
        assertThat(scores.get(2)).isGreaterThan(scores.get(1));
        assertThat(scores.get(1)).isZero();
    }

    @Test
    void emptyQueryScoresZero() {
        assertThat(KeywordScorer.bm25("the", List.of("the text"))).containsExactly(0d);
    }

    @Test
    void tokenizerRemovesStopWordsAndStemsPlurals() {
        assertThat(TextTokenizer.tokenize("What are the PTO Policies?")).containsExactly("pto", "policy");
        assertThat(TextTokenizer.tokenize("15 days")).containsExactly("15", "day");
    }
}
