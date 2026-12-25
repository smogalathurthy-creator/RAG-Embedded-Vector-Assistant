package com.portfolio.rag.service;

import com.portfolio.rag.TestFixtures;
import com.portfolio.rag.dto.ChatRequest;
import com.portfolio.rag.dto.ChatResponse;
import com.portfolio.rag.dto.SearchMode;
import com.portfolio.rag.dto.TokenUsageDto;
import com.portfolio.rag.mapper.ChunkMapper;
import com.portfolio.rag.model.UsageEventType;
import com.portfolio.rag.vector.HybridSearchService;
import dev.langchain4j.data.message.UserMessage;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RagServiceTest {

    private HybridSearchService search;
    private LlmService llm;
    private ChatMemoryService memory;
    private RagService rag;

    @BeforeEach
    void setUp() {
        search = mock(HybridSearchService.class);
        llm = mock(LlmService.class);
        memory = mock(ChatMemoryService.class);
        rag = new RagService(search, new PromptBuilder(), llm, new CitationService(new ChunkMapper()), memory,
                TestFixtures.ragProperties(), new SimpleMeterRegistry());
    }

    @Test
    void answersFromContextWithCitations() {
        when(search.search(eq("What are PTO policies?"), eq(5), eq(SearchMode.HYBRID), any())).thenReturn(List.of(
                TestFixtures.scored("c1", "HRPolicy.pdf", 12, "Employees receive 15 PTO days annually.", 0.8),
                TestFixtures.scored("c2", "Other.pdf", 1, "Irrelevant", 0.2)));
        when(llm.chat(any(), eq(UsageEventType.CHAT_COMPLETION))).thenReturn(
                new LlmService.LlmResult("Employees receive 15 PTO days annually [1].", new TokenUsageDto(100, 20, 120), 50));

        RagService.RagResult result = rag.generateAnswer("What are PTO policies?", List.of());

        assertThat(result.answer()).contains("15 PTO days");
        assertThat(result.context()).hasSize(1); // below min-score chunk filtered out
        assertThat(result.citations()).singleElement().satisfies(c -> {
            assertThat(c.document()).isEqualTo("HRPolicy.pdf");
            assertThat(c.page()).isEqualTo(12);
        });
        assertThat(result.usage().totalTokens()).isEqualTo(120);
    }

    @Test
    void returnsFallbackWithoutCallingLlmWhenNoContext() {
        when(search.search(anyString(), anyInt(), any(), any())).thenReturn(List.of());
        RagService.RagResult result = rag.generateAnswer("Unknown?", List.of());
        assertThat(result.answer()).isEqualTo(PromptBuilder.NO_ANSWER);
        assertThat(result.citations()).isEmpty();
        verify(llm, never()).chat(any(), any());
    }

    @Test
    void rewritesFollowUpQuestionUsingHistory() {
        when(llm.chat(any(), eq(UsageEventType.QUERY_REWRITE))).thenReturn(
                new LlmService.LlmResult("PTO policy for contractors", new TokenUsageDto(10, 5, 15), 5));
        when(search.search(eq("PTO policy for contractors"), anyInt(), any(), any())).thenReturn(List.of());

        RagService.RagResult result = rag.generateAnswer("and contractors?", List.of(UserMessage.from("PTO?")));

        assertThat(result.retrievalQuery()).isEqualTo("PTO policy for contractors");
        assertThat(result.usage().totalTokens()).isEqualTo(15);
    }

    @Test
    void chatPersistsTurn() {
        when(memory.getConversationMemory(anyString(), anyString(), anyInt())).thenReturn(List.of());
        when(search.search(anyString(), anyInt(), any(), any())).thenReturn(List.of());

        ChatResponse response = rag.chat(new ChatRequest("123", "What are PTO policies?"));

        assertThat(response.sessionId()).isEqualTo("123");
        assertThat(response.answeredFromContext()).isFalse();
        verify(memory).saveTurn(eq("123"), anyString(), eq("What are PTO policies?"), eq(PromptBuilder.NO_ANSWER),
                eq(List.of()), anyLong(), any());
    }
}
