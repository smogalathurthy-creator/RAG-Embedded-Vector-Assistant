package com.portfolio.rag.evaluation;

import com.portfolio.rag.service.PromptBuilder;
import com.portfolio.rag.vector.TextTokenizer;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministic, reference-based RAG metrics (inspired by RAGAS). They require no LLM calls and are used for
 * context precision / recall and as a fallback for faithfulness / relevance when LLM-as-judge is disabled.
 */
public final class EvaluationMetrics {

    /** Minimum share of expected-answer terms a chunk must contain to be considered relevant. */
    static final double RELEVANCE_THRESHOLD = 0.3;

    private EvaluationMetrics() {
    }

    /**
     * Share of distinct reference terms that appear in the candidate.
     *
     * @param reference reference text
     * @param candidate candidate text
     * @return coverage in [0, 1]
     */
    public static double termCoverage(String reference, String candidate) {
        Set<String> ref = new HashSet<>(TextTokenizer.tokenize(reference));
        if (ref.isEmpty()) {
            return 0d;
        }
        Set<String> cand = new HashSet<>(TextTokenizer.tokenize(candidate));
        long hits = ref.stream().filter(cand::contains).count();
        return (double) hits / ref.size();
    }

    /**
     * Context recall: how much of the ground-truth answer is supported by the retrieved context.
     *
     * @param expectedAnswer ground truth
     * @param contexts       retrieved chunk texts
     * @return recall in [0, 1]
     */
    public static double contextRecall(String expectedAnswer, List<String> contexts) {
        if (isNegativeCase(expectedAnswer)) {
            return 1d;
        }
        return termCoverage(expectedAnswer, String.join(" ", contexts));
    }

    /**
     * Context precision as rank-aware average precision: relevant chunks ranked higher score better.
     *
     * @param expectedAnswer ground truth
     * @param contexts       retrieved chunk texts in rank order
     * @return precision in [0, 1]
     */
    public static double contextPrecision(String expectedAnswer, List<String> contexts) {
        if (contexts.isEmpty()) {
            return isNegativeCase(expectedAnswer) ? 1d : 0d;
        }
        if (isNegativeCase(expectedAnswer)) {
            return 0d;
        }
        double sumPrecision = 0;
        int relevant = 0;
        for (int k = 0; k < contexts.size(); k++) {
            if (termCoverage(expectedAnswer, contexts.get(k)) >= RELEVANCE_THRESHOLD) {
                relevant++;
                sumPrecision += (double) relevant / (k + 1);
            }
        }
        return relevant == 0 ? 0d : sumPrecision / relevant;
    }

    /**
     * Heuristic faithfulness: share of answer terms grounded in the context. A refusal is perfectly faithful.
     *
     * @param answer   generated answer
     * @param contexts retrieved chunk texts
     * @return faithfulness in [0, 1]
     */
    public static double heuristicFaithfulness(String answer, List<String> contexts) {
        if (isRefusal(answer)) {
            return 1d;
        }
        return termCoverage(stripMarkers(answer), String.join(" ", contexts));
    }

    /**
     * Heuristic answer relevance: token-level F1 between generated and expected answer.
     *
     * @param answer         generated answer
     * @param expectedAnswer ground truth
     * @return F1 in [0, 1]
     */
    public static double heuristicRelevance(String answer, String expectedAnswer) {
        if (isNegativeCase(expectedAnswer)) {
            return isRefusal(answer) ? 1d : 0d;
        }
        if (isRefusal(answer)) {
            return 0d;
        }
        double recall = termCoverage(expectedAnswer, answer);
        double precision = termCoverage(stripMarkers(answer), expectedAnswer);
        return precision + recall == 0 ? 0d : 2 * precision * recall / (precision + recall);
    }

    /**
     * @param values scores
     * @return arithmetic mean rounded to 4 decimals (0 for empty)
     */
    public static double mean(List<Double> values) {
        return round(values.stream().mapToDouble(Double::doubleValue).average().orElse(0d));
    }

    /**
     * @param value value
     * @return value rounded to 4 decimals and clamped to [0, 1]
     */
    public static double round(double value) {
        double clamped = Math.max(0d, Math.min(1d, value));
        return Math.round(clamped * 10_000d) / 10_000d;
    }

    /**
     * @param expectedAnswer ground truth
     * @return true when the test expects the assistant to refuse
     */
    static boolean isNegativeCase(String expectedAnswer) {
        return isRefusal(expectedAnswer);
    }

    static boolean isRefusal(String text) {
        return text != null && text.contains(PromptBuilder.NO_ANSWER);
    }

    private static String stripMarkers(String text) {
        return text == null ? "" : text.replaceAll("\\[\\d{1,2}]", " ");
    }
}
