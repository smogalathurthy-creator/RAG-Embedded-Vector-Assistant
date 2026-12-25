package com.portfolio.rag.evaluation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.rag.dto.TokenUsageDto;
import com.portfolio.rag.model.UsageEventType;
import com.portfolio.rag.service.LlmService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LlmJudgeTest {

    private final LlmService llm = mock(LlmService.class);
    private final LlmJudge judge = new LlmJudge(llm, new ObjectMapper());

    @Test
    void parsesScoreFromJsonWrappedInText() {
        assertThat(judge.parseScore("Here: ```json\n{\"score\": 0.85, \"reason\": \"ok\"}\n```").getAsDouble())
                .isEqualTo(0.85);
    }

    @Test
    void clampsAndRejectsInvalidOutput() {
        assertThat(judge.parseScore("{\"score\": 3}").getAsDouble()).isEqualTo(1d);
        assertThat(judge.parseScore("no json")).isEmpty();
        assertThat(judge.parseScore("{\"score\": \"high\"}")).isEmpty();
        assertThat(judge.parseScore(null)).isEmpty();
    }

    @Test
    void callsLlmAndFallsBackOnFailure() {
        when(llm.chat(any(), eq(UsageEventType.EVALUATION_JUDGE)))
                .thenReturn(new LlmService.LlmResult("{\"score\":0.9}", TokenUsageDto.empty(), 1))
                .thenThrow(new RuntimeException("down"));
        assertThat(judge.faithfulness("q", "a", "c").getAsDouble()).isEqualTo(0.9);
        assertThat(judge.relevance("q", "a", "e")).isEmpty();
    }
}
