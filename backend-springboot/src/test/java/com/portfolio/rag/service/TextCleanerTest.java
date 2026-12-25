package com.portfolio.rag.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextCleanerTest {

    @Test
    void normalisesWhitespaceAndLineEndings() {
        assertThat(TextCleaner.clean("  Hello\t\t world \r\n\r\n\r\n\r\nNext   line  "))
                .isEqualTo("Hello world\n\nNext line");
    }

    @Test
    void joinsHyphenatedLineBreaks() {
        assertThat(TextCleaner.clean("enter-\nprise knowledge")).isEqualTo("enterprise knowledge");
    }

    @Test
    void removesControlCharactersAndLigatures() {
        assertThat(TextCleaner.clean("ef\uFB01cient\u0007 work")).isEqualTo("efficient work");
    }

    @Test
    void handlesNullAndBlank() {
        assertThat(TextCleaner.clean(null)).isEmpty();
        assertThat(TextCleaner.clean("  ")).isEmpty();
    }
}
