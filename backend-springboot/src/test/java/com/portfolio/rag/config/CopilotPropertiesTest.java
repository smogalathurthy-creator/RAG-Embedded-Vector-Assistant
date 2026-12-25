package com.portfolio.rag.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class CopilotPropertiesTest {

    private static CopilotProperties props(String token, String model) {
        return new CopilotProperties(true, token, model, "/tmp/copilot", Duration.ofSeconds(1), Duration.ofSeconds(2));
    }

    @Test
    void blankModelUsesAccountDefault() {
        assertThat(props(null, " ").modelOrNull()).isNull();
        assertThat(props(null, null).modelLabel()).isEqualTo(CopilotProperties.DEFAULT_MODEL_LABEL);
        assertThat(props(null, " gpt-6.1-terra ").modelOrNull()).isEqualTo("gpt-6.1-terra");
    }

    @Test
    void detectsExplicitToken() {
        assertThat(props("", null).hasGithubToken()).isFalse();
        assertThat(props("gho_secret", null).hasGithubToken()).isTrue();
    }

    @Test
    void toStringNeverContainsToken() {
        assertThat(props("gho_secret", null).toString()).doesNotContain("gho_secret").contains("****");
    }
}
