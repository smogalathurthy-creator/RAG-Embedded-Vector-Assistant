package com.portfolio.rag.vector;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lightweight English tokenizer (lower-casing, punctuation split, stop-word removal) used for keyword
 * fallback scoring and evaluation metrics.
 */
public final class TextTokenizer {

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "but", "by", "can", "do", "does", "for", "from", "has",
            "have", "how", "i", "if", "in", "into", "is", "it", "its", "may", "of", "on", "or", "our", "should",
            "so", "than", "that", "the", "their", "them", "then", "there", "these", "they", "this", "to", "was",
            "we", "what", "when", "where", "which", "who", "will", "with", "would", "you", "your", "all", "any",
            "each", "per", "been", "were", "not", "no", "about", "also");

    private TextTokenizer() {
    }

    /**
     * @param text input text
     * @return content tokens (stop-words removed)
     */
    public static List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        List<String> tokens = new ArrayList<>();
        for (String raw : normalized.split("[^\\p{L}\\p{Nd}]+")) {
            if (raw.length() > 1 && !STOP_WORDS.contains(raw)) {
                tokens.add(stem(raw));
            } else if (raw.length() == 1 && Character.isDigit(raw.charAt(0))) {
                tokens.add(raw);
            }
        }
        return tokens;
    }

    /** Minimal plural stemming so "days" matches "day". */
    static String stem(String token) {
        if (token.length() > 4 && token.endsWith("ies")) {
            return token.substring(0, token.length() - 3) + "y";
        }
        if (token.length() > 3 && token.endsWith("s") && !token.endsWith("ss")) {
            return token.substring(0, token.length() - 1);
        }
        return token;
    }
}
