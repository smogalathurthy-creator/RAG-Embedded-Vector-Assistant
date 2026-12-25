package com.portfolio.rag.service;

import com.portfolio.rag.config.CopilotProperties;
import com.portfolio.rag.dto.TokenUsageDto;
import com.portfolio.rag.exception.AiServiceException;
import com.portfolio.rag.model.UsageEventType;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Thin gateway around the GitHub Copilot chat model adding error translation and usage tracking.
 */
@Slf4j
@Service
public class LlmService {

    private final ObjectProvider<ChatModel> chatModelProvider;
    private final CopilotProperties copilotProperties;
    private final UsageTrackingService usageTrackingService;

    /**
     * @param chatModelProvider    lazily resolved chat model (absent when Copilot is disabled)
     * @param copilotProperties    Copilot settings
     * @param usageTrackingService usage recorder
     */
    public LlmService(ObjectProvider<ChatModel> chatModelProvider, CopilotProperties copilotProperties,
                      UsageTrackingService usageTrackingService) {
        this.chatModelProvider = chatModelProvider;
        this.copilotProperties = copilotProperties;
        this.usageTrackingService = usageTrackingService;
    }

    /**
     * Result of a chat completion.
     *
     * @param text      generated text
     * @param usage     token usage
     * @param latencyMs call latency
     */
    public record LlmResult(String text, TokenUsageDto usage, long latencyMs) { }

    /**
     * Sends messages to the chat model.
     *
     * @param messages system/user/ai messages
     * @param type     usage category for metrics
     * @return generated answer with usage
     */
    public LlmResult chat(List<ChatMessage> messages, UsageEventType type) {
        ChatModel model = chatModelProvider.getIfAvailable();
        if (model == null) {
            throw new AiServiceException("GitHub Copilot chat is disabled. Set COPILOT_ENABLED=true.");
        }
        long began = System.currentTimeMillis();
        ChatResponse response;
        try {
            response = model.chat(ChatRequest.builder().messages(messages).build());
        } catch (AiServiceException ex) {
            log.error("Chat completion failed type={}: {}", type, ex.getMessage(), ex);
            throw ex;
        } catch (RuntimeException ex) {
            log.error("Chat completion failed type={}", type, ex);
            throw new AiServiceException("Language model request failed", ex);
        }
        long latency = System.currentTimeMillis() - began;
        TokenUsage usage = response.tokenUsage();
        int in = usage == null || usage.inputTokenCount() == null ? 0 : usage.inputTokenCount();
        int out = usage == null || usage.outputTokenCount() == null ? 0 : usage.outputTokenCount();
        String modelName = response.modelName() == null ? copilotProperties.modelLabel() : response.modelName();
        usageTrackingService.record(type, modelName, in, out, latency, 1);
        String text = response.aiMessage() == null || response.aiMessage().text() == null
                ? "" : response.aiMessage().text().trim();
        return new LlmResult(text, new TokenUsageDto(in, out, in + out), latency);
    }
}
