package com.portfolio.rag.vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Okapi BM25 implementation used when Atlas Search is unavailable (e.g. plain MongoDB in tests).
 * Atlas Search itself uses Lucene BM25, so ranking behaviour stays consistent.
 */
public final class KeywordScorer {

    private static final double K1 = 1.2;
    private static final double B = 0.75;

    private KeywordScorer() {
    }

    /**
     * Scores each document against the query.
     *
     * @param query     query text
     * @param documents corpus texts
     * @return BM25 score per document (same order as input)
     */
    public static List<Double> bm25(String query, List<String> documents) {
        List<String> queryTerms = TextTokenizer.tokenize(query);
        List<List<String>> docTokens = documents.stream().map(TextTokenizer::tokenize).toList();
        int n = docTokens.size();
        List<Double> scores = new ArrayList<>(n);
        if (n == 0 || queryTerms.isEmpty()) {
            documents.forEach(d -> scores.add(0d));
            return scores;
        }
        double avgLen = docTokens.stream().mapToInt(List::size).average().orElse(1d);
        Map<String, Integer> documentFrequency = new HashMap<>();
        for (List<String> tokens : docTokens) {
            tokens.stream().distinct().forEach(t -> documentFrequency.merge(t, 1, Integer::sum));
        }
        for (List<String> tokens : docTokens) {
            Map<String, Integer> tf = new HashMap<>();
            tokens.forEach(t -> tf.merge(t, 1, Integer::sum));
            double score = 0;
            for (String term : queryTerms.stream().distinct().toList()) {
                int f = tf.getOrDefault(term, 0);
                if (f == 0) {
                    continue;
                }
                int df = documentFrequency.getOrDefault(term, 0);
                double idf = Math.log(1 + (n - df + 0.5) / (df + 0.5));
                score += idf * (f * (K1 + 1)) / (f + K1 * (1 - B + B * tokens.size() / Math.max(avgLen, 1d)));
            }
            scores.add(score);
        }
        return scores;
    }
}
