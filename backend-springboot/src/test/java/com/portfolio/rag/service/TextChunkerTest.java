package com.portfolio.rag.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TextChunkerTest {

    private static String words(int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append("word").append(i).append(i % 12 == 11 ? ". " : " ");
        }
        return sb.toString().trim();
    }

    @Test
    void shortTextProducesSingleChunk() {
        assertThat(TextChunker.chunk("Employees receive 15 PTO days.", 500, 100))
                .containsExactly("Employees receive 15 PTO days.");
    }

    @Test
    void emptyTextProducesNoChunks() {
        assertThat(TextChunker.chunk("   ", 500, 100)).isEmpty();
        assertThat(TextChunker.chunk(null, 500, 100)).isEmpty();
    }

    @Test
    void chunksRespectMaximumSizeAndDoNotSplitWords() {
        String text = words(400);
        List<String> chunks = TextChunker.chunk(text, 500, 100);
        assertThat(chunks).hasSizeGreaterThan(3);
        assertThat(chunks).allSatisfy(c -> {
            assertThat(c.length()).isLessThanOrEqualTo(500);
            assertThat(c).startsWith("word");
            assertThat(c).matches(".*word\\d+\\.?$");
        });
    }

    @Test
    void consecutiveChunksOverlap() {
        List<String> chunks = TextChunker.chunk(words(400), 500, 100);
        for (int i = 1; i < chunks.size(); i++) {
            String previous = chunks.get(i - 1);
            String firstWord = chunks.get(i).split(" ")[0];
            assertThat(previous).contains(firstWord);
        }
    }

    @Test
    void coversWholeText() {
        String text = words(300);
        List<String> chunks = TextChunker.chunk(text, 500, 100);
        assertThat(chunks.getFirst()).startsWith("word0 ");
        assertThat(chunks.getLast()).endsWith("word299.");
    }

    @Test
    void rejectsInvalidParameters() {
        assertThatThrownBy(() -> TextChunker.chunk("x", 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TextChunker.chunk("x", 100, 100)).isInstanceOf(IllegalArgumentException.class);
    }
}
