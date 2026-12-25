package com.portfolio.rag.vector;

import java.util.List;

/** Vector utilities used by the in-application similarity fallback. */
public final class VectorMath {

    private VectorMath() {
    }

    /**
     * Cosine similarity of two equally sized vectors.
     *
     * @param a first vector
     * @param b second vector
     * @return cosine similarity in [-1, 1]; 0 when either vector is empty / zero
     */
    public static double cosine(List<Double> a, List<Double> b) {
        if (a == null || b == null || a.isEmpty() || a.size() != b.size()) {
            return 0d;
        }
        double dot = 0;
        double normA = 0;
        double normB = 0;
        for (int i = 0; i < a.size(); i++) {
            double x = a.get(i);
            double y = b.get(i);
            dot += x * y;
            normA += x * x;
            normB += y * y;
        }
        if (normA == 0 || normB == 0) {
            return 0d;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    /**
     * Converts cosine similarity to the score scale used by Atlas Vector Search ({@code (1 + cos) / 2}),
     * so that fallback and Atlas scores are comparable.
     *
     * @param cosine cosine similarity
     * @return score in [0, 1]
     */
    public static double atlasCosineScore(double cosine) {
        return (1d + cosine) / 2d;
    }
}
