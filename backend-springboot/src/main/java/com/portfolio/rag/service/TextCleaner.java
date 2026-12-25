package com.portfolio.rag.service;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Normalises raw extracted text before chunking.
 *
 * <ul>
 *   <li>Unicode NFKC normalisation (ligatures, full-width chars)</li>
 *   <li>Removes control characters (keeps newlines)</li>
 *   <li>Re-joins words hyphenated across line breaks ("enter-\nprise" -> "enterprise")</li>
 *   <li>Collapses repeated spaces and blank lines</li>
 * </ul>
 */
public final class TextCleaner {

    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\n\t]]");
    private static final Pattern HYPHEN_BREAK = Pattern.compile("(\\p{L})-\\n(\\p{Ll})");
    private static final Pattern SPACES = Pattern.compile("[ \\t\\u00A0]+");
    private static final Pattern SPACE_AROUND_NEWLINE = Pattern.compile(" *\\n *");
    private static final Pattern MANY_NEWLINES = Pattern.compile("\\n{3,}");

    private TextCleaner() {
    }

    /**
     * @param raw raw text
     * @return cleaned text, never null
     */
    public static String clean(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String text = Normalizer.normalize(raw, Normalizer.Form.NFKC)
                .replace("\r\n", "\n").replace('\r', '\n');
        text = CONTROL.matcher(text).replaceAll(" ");
        text = HYPHEN_BREAK.matcher(text).replaceAll("$1$2");
        text = SPACES.matcher(text).replaceAll(" ");
        text = SPACE_AROUND_NEWLINE.matcher(text).replaceAll("\n");
        text = MANY_NEWLINES.matcher(text).replaceAll("\n\n");
        return text.trim();
    }
}
