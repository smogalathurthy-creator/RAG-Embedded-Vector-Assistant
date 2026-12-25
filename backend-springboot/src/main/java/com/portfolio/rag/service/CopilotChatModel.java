package com.portfolio.rag.service;

import com.microsoft.copilot.CopilotClient;
import com.microsoft.copilot.CopilotSession;
import com.microsoft.copilot.SystemMessageMode;
import com.microsoft.copilot.generated.AssistantMessageEvent;
import com.microsoft.copilot.generated.AssistantUsageEvent;
import com.microsoft.copilot.rpc.CreateSessionOptions;
import com.microsoft.copilot.rpc.GetAuthStatusResponse;
import com.microsoft.copilot.rpc.MessageOptions;
import com.microsoft.copilot.rpc.PermissionHandler;
import com.microsoft.copilot.rpc.PermissionRequestResult;
import com.microsoft.copilot.rpc.SessionPermissionOptions;
import com.microsoft.copilot.rpc.SessionToolOptions;
import com.microsoft.copilot.rpc.SystemMessageConfig;
import com.portfolio.rag.config.CopilotProperties;
import com.portfolio.rag.exception.AiServiceException;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.TextContent;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.ModelProvider;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.FinishReason;
import dev.langchain4j.model.output.TokenUsage;
import lombok.extern.slf4j.Slf4j;

import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * LangChain4j {@link ChatModel} backed by the GitHub Copilot SDK.
 *
 * <p>Each request runs in a fresh, tool-less Copilot session so conversations never leak between users:
 * <ul>
 *   <li>the client runs in {@code EMPTY} mode (no ambient CLI features),</li>
 *   <li>no tools are exposed and every permission request is rejected,</li>
 *   <li>the RAG system prompt fully replaces Copilot's default system prompt,</li>
 *   <li>the session is closed and deleted after the answer is received.</li>
 * </ul>
 * Prior turns are rendered into the prompt because the application owns conversation memory.
 * Sampling parameters (temperature, max tokens) are not exposed by Copilot and are ignored.</p>
 */
@Slf4j
public class CopilotChatModel implements ChatModel {

    static final String TOOLS_DISABLED_FEEDBACK = "Tools are disabled for this application.";

    private static final PermissionHandler REJECT_ALL = (request, invocation) ->
            CompletableFuture.completedFuture(PermissionRequestResult.reject(TOOLS_DISABLED_FEEDBACK));

    private final CopilotClient client;
    private final CopilotProperties properties;
    private final Object startLock = new Object();
    private volatile boolean ready;

    /**
     * @param client     Copilot client (started lazily on first request)
     * @param properties Copilot settings
     */
    public CopilotChatModel(CopilotClient client, CopilotProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    public ChatResponse doChat(ChatRequest chatRequest) {
        ensureReady();
        String model = chatRequest.modelName() != null ? chatRequest.modelName() : properties.modelOrNull();
        CreateSessionOptions sessionOptions = sessionOptions(model, systemPrompt(chatRequest.messages()));
        String prompt = renderConversation(chatRequest.messages());

        CopilotSession session = await(client.createSession(sessionOptions), properties.startupTimeout().toMillis(),
                "create Copilot session");
        String sessionId = session.getSessionId();
        AtomicLong inputTokens = new AtomicLong();
        AtomicLong outputTokens = new AtomicLong();
        try (Closeable ignored = session.on(AssistantUsageEvent.class, event -> {
            AssistantUsageEvent.AssistantUsageEventData data = event.getData();
            if (data != null) {
                inputTokens.addAndGet(data.inputTokens() == null ? 0 : data.inputTokens());
                outputTokens.addAndGet(data.outputTokens() == null ? 0 : data.outputTokens());
            }
        })) {
            long timeoutMs = properties.requestTimeout().toMillis();
            AssistantMessageEvent reply = await(session.sendAndWait(new MessageOptions().setPrompt(prompt), timeoutMs),
                    timeoutMs + 5_000, "receive Copilot response");
            AssistantMessageEvent.AssistantMessageEventData data = reply == null ? null : reply.getData();
            String text = data == null || data.content() == null ? "" : data.content();
            String usedModel = data != null && data.model() != null ? data.model() : properties.modelLabel();
            return ChatResponse.builder()
                    .aiMessage(AiMessage.from(text))
                    .modelName(usedModel)
                    .tokenUsage(new TokenUsage(Math.toIntExact(inputTokens.get()), Math.toIntExact(outputTokens.get())))
                    .finishReason(FinishReason.STOP)
                    .build();
        } catch (IOException ex) {
            throw new AiServiceException("Copilot session event handling failed", ex);
        } finally {
            closeAndDelete(session, sessionId);
        }
    }

    @Override
    public ModelProvider provider() {
        return ModelProvider.OTHER;
    }

    /** Starts the runtime once and verifies the GitHub account is authenticated for Copilot. */
    void ensureReady() {
        if (ready) {
            return;
        }
        synchronized (startLock) {
            if (ready) {
                return;
            }
            long timeoutMs = properties.startupTimeout().toMillis();
            await(client.start(), timeoutMs, "start Copilot runtime");
            GetAuthStatusResponse auth = await(client.getAuthStatus(), timeoutMs, "check Copilot authentication");
            if (auth == null || !auth.isAuthenticated()) {
                throw new AiServiceException("GitHub Copilot is not authenticated. Set COPILOT_GITHUB_TOKEN to a token "
                        + "with Copilot access, or sign in with the GitHub CLI.");
            }
            log.info("GitHub Copilot runtime ready (auth={}, model={})", auth.getAuthType(), properties.modelLabel());
            ready = true;
        }
    }

    /**
     * Builds hardened session options: no tools, all permissions rejected, custom system prompt.
     *
     * @param model        model id or null for the account default
     * @param systemPrompt system prompt (may be blank)
     * @return session options
     */
    static CreateSessionOptions sessionOptions(String model, String systemPrompt) {
        CreateSessionOptions options = new CreateSessionOptions()
                .setClientName("rag-embedded-vector-assistant")
                .setTools(new SessionToolOptions().setAvailableTools(List.of()))
                .setPermissions(new SessionPermissionOptions().setOnRequest(REJECT_ALL));
        if (model != null) {
            options.setModel(model);
        }
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            options.setSystemMessage(new SystemMessageConfig().setMode(SystemMessageMode.REPLACE).setContent(systemPrompt));
        }
        return options;
    }

    /**
     * @param messages chat messages
     * @return all system message texts joined by blank lines
     */
    static String systemPrompt(List<ChatMessage> messages) {
        return messages.stream()
                .filter(SystemMessage.class::isInstance)
                .map(m -> ((SystemMessage) m).text())
                .collect(Collectors.joining("\n\n"));
    }

    /**
     * Renders non-system messages into a single prompt. A lone user message is sent verbatim; multi-turn
     * histories are rendered as a labelled transcript followed by the latest user message.
     *
     * @param messages chat messages
     * @return prompt text
     */
    static String renderConversation(List<ChatMessage> messages) {
        List<ChatMessage> turns = messages.stream().filter(m -> !(m instanceof SystemMessage)).toList();
        if (turns.isEmpty()) {
            throw new IllegalArgumentException("At least one user message is required");
        }
        if (turns.size() == 1) {
            return textOf(turns.getFirst());
        }
        List<String> history = new ArrayList<>();
        for (ChatMessage turn : turns.subList(0, turns.size() - 1)) {
            history.add(roleOf(turn) + ": " + textOf(turn));
        }
        ChatMessage latest = turns.getLast();
        return "Conversation so far:\n" + String.join("\n", history)
                + "\n\nLatest " + roleOf(latest).toLowerCase() + " message:\n" + textOf(latest);
    }

    private static String roleOf(ChatMessage message) {
        return switch (message) {
            case UserMessage ignored -> "User";
            case AiMessage ignored -> "Assistant";
            default -> throw new IllegalArgumentException("Unsupported message type: " + message.type());
        };
    }

    private static String textOf(ChatMessage message) {
        return switch (message) {
            case UserMessage user -> user.contents().stream()
                    .filter(TextContent.class::isInstance)
                    .map(c -> ((TextContent) c).text())
                    .collect(Collectors.joining("\n"));
            case AiMessage ai -> ai.text() == null ? "" : ai.text();
            case SystemMessage system -> system.text();
            default -> throw new IllegalArgumentException("Unsupported message type: " + message.type());
        };
    }

    private void closeAndDelete(CopilotSession session, String sessionId) {
        try {
            session.close();
        } catch (RuntimeException ex) {
            log.debug("Closing Copilot session {} failed: {}", sessionId, ex.getMessage());
        }
        try {
            client.deleteSession(sessionId).get(properties.startupTimeout().toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException | RuntimeException ex) {
            log.debug("Deleting Copilot session {} failed: {}", sessionId, ex.getMessage());
        }
    }

    private static <T> T await(CompletableFuture<T> future, long timeoutMs, String action) {
        try {
            return future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiServiceException("Interrupted while waiting to " + action, ex);
        } catch (TimeoutException ex) {
            future.cancel(true);
            throw new AiServiceException("Timed out waiting to " + action, ex);
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause() == null ? ex : ex.getCause();
            throw new AiServiceException("Failed to " + action, cause);
        }
    }
}
