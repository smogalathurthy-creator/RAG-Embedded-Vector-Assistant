package com.portfolio.rag.service;

import com.portfolio.rag.config.CopilotProperties;
import com.portfolio.rag.exception.AiServiceException;
import com.portfolio.rag.model.UsageEventType;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LlmServiceTest {

    private final CopilotProperties props = new CopilotProperties(true, null, null, "/tmp/x",
            Duration.ofSeconds(1), Duration.ofSeconds(1));

    @SuppressWarnings("unchecked")
    private LlmService service(ChatModel model, UsageTrackingService usage) {
        ObjectProvider<ChatModel> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(model);
        return new LlmService(provider, props, usage);
    }

    @Test
    void recordsUsageWithReportedModel() {
        ChatModel model = mock(ChatModel.class);
        UsageTrackingService usage = mock(UsageTrackingService.class);
        when(model.chat(any(ChatRequest.class))).thenReturn(ChatResponse.builder()
                .aiMessage(AiMessage.from(" answer ")).modelName("claude-sonnet-5.5")
                .tokenUsage(new TokenUsage(10, 4)).build());

        LlmService.LlmResult result = service(model, usage).chat(List.of(UserMessage.from("q")), UsageEventType.CHAT_COMPLETION);

        assertThat(result.text()).isEqualTo("answer");
        assertThat(result.usage().totalTokens()).isEqualTo(14);
        verify(usage).record(eq(UsageEventType.CHAT_COMPLETION), eq("claude-sonnet-5.5"), eq(10), eq(4), anyLong(), eq(1));
    }

    @Test
    void failsClearlyWhenCopilotDisabled() {
        assertThatThrownBy(() -> service(null, mock(UsageTrackingService.class))
                .chat(List.of(UserMessage.from("q")), UsageEventType.CHAT_COMPLETION))
                .isInstanceOf(AiServiceException.class).hasMessageContaining("COPILOT_ENABLED");
    }

    @Test
    void preservesCopilotErrorMessages() {
        ChatModel model = mock(ChatModel.class);
        when(model.chat(any(ChatRequest.class))).thenThrow(new AiServiceException("GitHub Copilot is not authenticated"));
        assertThatThrownBy(() -> service(model, mock(UsageTrackingService.class))
                .chat(List.of(UserMessage.from("q")), UsageEventType.CHAT_COMPLETION))
                .isInstanceOf(AiServiceException.class).hasMessageContaining("not authenticated");
    }

    @Test
    void wrapsUnexpectedErrors() {
        ChatModel model = mock(ChatModel.class);
        when(model.chat(any(ChatRequest.class))).thenThrow(new IllegalStateException("boom"));
        assertThatThrownBy(() -> service(model, mock(UsageTrackingService.class))
                .chat(List.of(UserMessage.from("q")), UsageEventType.CHAT_COMPLETION))
                .isInstanceOf(AiServiceException.class).hasMessage("Language model request failed");
    }
}
