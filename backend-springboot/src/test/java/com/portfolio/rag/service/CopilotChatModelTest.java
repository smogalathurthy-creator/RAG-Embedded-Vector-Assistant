package com.portfolio.rag.service;

import com.microsoft.copilot.CopilotClient;
import com.microsoft.copilot.CopilotSession;
import com.microsoft.copilot.SystemMessageMode;
import com.microsoft.copilot.generated.AssistantMessageEvent;
import com.microsoft.copilot.rpc.CreateSessionOptions;
import com.microsoft.copilot.rpc.GetAuthStatusResponse;
import com.microsoft.copilot.rpc.MessageOptions;
import com.portfolio.rag.config.CopilotProperties;
import com.portfolio.rag.exception.AiServiceException;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.Closeable;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CopilotChatModelTest {

    private final CopilotProperties props = new CopilotProperties(true, null, "claude-sonnet-5.5", "/tmp/x",
            Duration.ofSeconds(5), Duration.ofSeconds(10));

    private CopilotClient client;
    private CopilotSession session;

    @BeforeEach
    void setUp() throws Exception {
        client = mock(CopilotClient.class);
        session = mock(CopilotSession.class);
        when(client.start()).thenReturn(CompletableFuture.completedFuture(null));
        when(client.getAuthStatus()).thenReturn(CompletableFuture.completedFuture(
                new GetAuthStatusResponse().setAuthenticated(true)));
        when(client.createSession(any())).thenReturn(CompletableFuture.completedFuture(session));
        when(client.deleteSession(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(session.getSessionId()).thenReturn("s-1");
        when(session.on(eq(com.microsoft.copilot.generated.AssistantUsageEvent.class), any()))
                .thenReturn(mock(Closeable.class));
    }

    private static AssistantMessageEvent reply(String content, String model) {
        AssistantMessageEvent event = new AssistantMessageEvent();
        event.setData(AssistantMessageEvent.AssistantMessageEventData.builder().messageId("m-1").content(content).model(model).build());
        return event;
    }

    @Test
    void sendsHardenedSessionAndReturnsAnswer() {
        when(session.sendAndWait(any(MessageOptions.class), anyLong()))
                .thenReturn(CompletableFuture.completedFuture(reply("15 days [1].", "claude-sonnet-5.5")));
        CopilotChatModel model = new CopilotChatModel(client, props);

        ChatResponse response = model.chat(ChatRequest.builder()
                .messages(SystemMessage.from("Answer from context only."), UserMessage.from("How many PTO days?"))
                .build());

        assertThat(response.aiMessage().text()).isEqualTo("15 days [1].");
        assertThat(response.modelName()).isEqualTo("claude-sonnet-5.5");

        ArgumentCaptor<CreateSessionOptions> options = ArgumentCaptor.forClass(CreateSessionOptions.class);
        verify(client).createSession(options.capture());
        assertThat(options.getValue().getModel()).isEqualTo("claude-sonnet-5.5");
        assertThat(options.getValue().getTools().getAvailableTools()).isEmpty();
        assertThat(options.getValue().getSystemMessage().getMode()).isEqualTo(SystemMessageMode.REPLACE);
        assertThat(options.getValue().getSystemMessage().getContent()).isEqualTo("Answer from context only.");

        ArgumentCaptor<MessageOptions> message = ArgumentCaptor.forClass(MessageOptions.class);
        verify(session).sendAndWait(message.capture(), eq(10_000L));
        assertThat(message.getValue().getPrompt()).isEqualTo("How many PTO days?");

        var order = inOrder(session, client);
        order.verify(session).close();
        order.verify(client).deleteSession("s-1");
    }

    @Test
    void startsRuntimeOnlyOnce() {
        when(session.sendAndWait(any(MessageOptions.class), anyLong()))
                .thenReturn(CompletableFuture.completedFuture(reply("ok", null)));
        CopilotChatModel model = new CopilotChatModel(client, props);
        ChatRequest request = ChatRequest.builder().messages(UserMessage.from("hi")).build();

        ChatResponse first = model.chat(request);
        model.chat(request);

        verify(client, times(1)).start();
        assertThat(first.modelName()).isEqualTo("claude-sonnet-5.5");
    }

    @Test
    void failsClearlyWhenNotAuthenticated() {
        when(client.getAuthStatus()).thenReturn(CompletableFuture.completedFuture(
                new GetAuthStatusResponse().setAuthenticated(false)));
        CopilotChatModel model = new CopilotChatModel(client, props);

        assertThatThrownBy(() -> model.chat(ChatRequest.builder().messages(UserMessage.from("hi")).build()))
                .isInstanceOf(AiServiceException.class).hasMessageContaining("COPILOT_GITHUB_TOKEN");
        verify(client, never()).createSession(any());
    }

    @Test
    void wrapsSendFailuresAndStillCleansUp() {
        when(session.sendAndWait(any(MessageOptions.class), anyLong()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("quota exceeded")));
        CopilotChatModel model = new CopilotChatModel(client, props);

        assertThatThrownBy(() -> model.chat(ChatRequest.builder().messages(UserMessage.from("hi")).build()))
                .isInstanceOf(AiServiceException.class).hasRootCauseMessage("quota exceeded");
        verify(session).close();
        verify(client).deleteSession("s-1");
    }

    @Test
    void rendersMultiTurnHistoryAsTranscript() {
        String prompt = CopilotChatModel.renderConversation(List.of(
                SystemMessage.from("sys"),
                UserMessage.from("What is PTO?"),
                AiMessage.from("Paid time off."),
                UserMessage.from("Can I carry it over?")));

        assertThat(prompt).isEqualTo("Conversation so far:\nUser: What is PTO?\nAssistant: Paid time off."
                + "\n\nLatest user message:\nCan I carry it over?");
    }

    @Test
    void joinsSystemMessagesAndRejectsEmptyConversation() {
        assertThat(CopilotChatModel.systemPrompt(List.of(SystemMessage.from("a"), UserMessage.from("q"),
                SystemMessage.from("b")))).isEqualTo("a\n\nb");
        assertThatThrownBy(() -> CopilotChatModel.renderConversation(List.of(SystemMessage.from("only"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sessionOptionsOmitModelAndSystemWhenBlank() {
        CreateSessionOptions options = CopilotChatModel.sessionOptions(null, " ");
        assertThat(options.getModel()).isNull();
        assertThat(options.getSystemMessage()).isNull();
        assertThat(options.getPermissions().getOnRequest()).isNotNull();
    }
}
