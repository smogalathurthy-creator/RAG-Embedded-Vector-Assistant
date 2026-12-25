package com.portfolio.rag.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Boundary-aware sliding window chunker.
 *
 * <p>Window size and overlap are measured in characters (defaults 500 / 100). The end of each window is moved
 * back to the nearest paragraph, sentence or word boundary (never more than half a window) so chunks do not
 * cut words or sentences, and the next window starts {@code overlap} characters before the previous end
 * (aligned to a word start) to preserve context across chunk boundaries.</p>
 */
public final class TextChunker {

    private TextChunker() {
    }

    /**
     * @param text      cleaned text
     * @param chunkSize maximum characters per chunk
     * @param overlap   characters shared between consecutive chunks (must be &lt; chunkSize)
     * @return ordered chunks
     */
    public static List<String> chunk(String text, int chunkSize, int overlap) {
        if (chunkSize <= 0) {
            throw new IllegalArgumentException("chunkSize must be positive");
        }
        if (overlap < 0 || overlap >= chunkSize) {
            throw new IllegalArgumentException("overlap must be >= 0 and < chunkSize");
        }
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return chunks;
        }
        String source = text.strip();
        int length = source.length();
        int start = 0;
        while (start < length) {
            int end = Math.min(start + chunkSize, length);
            if (end < length) {
                end = findBreak(source, start, end, chunkSize);
            }
            String piece = source.substring(start, end).strip();
            if (!piece.isEmpty()) {
                chunks.add(piece);
            }
            if (end >= length) {
                break;
            }
            int next = alignToWordStart(source, Math.max(end - overlap, start + 1), end);
            start = next <= start ? end : next;
        }
        return chunks;
    }

    /** Prefers paragraph, then sentence, then whitespace boundaries in the second half of the window. */
    private static int findBreak(String text, int start, int end, int chunkSize) {
        int minEnd = start + chunkSize / 2;
        int paragraph = text.lastIndexOf("\n\n", end);
        if (paragraph >= minEnd) {
            return paragraph;
        }
        for (int i = end - 1; i >= minEnd; i--) {
            char c = text.charAt(i);
            if ((c == '.' || c == '!' || c == '?' || c == '\n') && i + 1 < text.length()
                    && Character.isWhitespace(text.charAt(i + 1))) {
                return i + 1;
            }
        }
        for (int i = end; i >= minEnd; i--) {
            if (Character.isWhitespace(text.charAt(i))) {
                return i;
            }
        }
        return end;
    }

    /** Moves the overlap start forward to the beginning of the next word (bounded by {@code limit}). */
    private static int alignToWordStart(String text, int position, int limit) {
        int pos = position;
        if (pos > 0 && !Character.isWhitespace(text.charAt(pos - 1))) {
            while (pos < limit && !Character.isWhitespace(text.charAt(pos))) {
                pos++;
            }
        }
        while (pos < limit && Character.isWhitespace(text.charAt(pos))) {
            pos++;
        }
        return pos;
    }
}
