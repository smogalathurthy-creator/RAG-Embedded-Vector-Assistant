package com.portfolio.rag.service;

import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.dto.ChatRequest;
import com.portfolio.rag.dto.ChatResponse;
import com.portfolio.rag.dto.CitationDto;
import com.portfolio.rag.dto.SearchMode;
import com.portfolio.rag.dto.TokenUsageDto;
import com.portfolio.rag.model.UsageEventType;
import com.portfolio.rag.security.SecurityUtils;
import com.portfolio.rag.vector.HybridSearchService;
import com.portfolio.rag.vector.ScoredChunk;
import dev.langchain4j.data.message.ChatMessage;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Retrieval Augmented Generation pipeline.
 *
 * <pre>
 * Question -&gt; (standalone rewrite) -&gt; Embedding -&gt; Hybrid Vector/Keyword Search -&gt; Retrieve Context
 *          -&gt; Build Prompt -&gt; Invoke GitHub Copilot -&gt; Citations -&gt; Response
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagService {

    private static final int MAX_REWRITE_LENGTH = 1000;

    private final HybridSearchService hybridSearchService;
    private final PromptBuilder promptBuilder;
    private final LlmService llmService;
    private final CitationService citationService;
    private final ChatMemoryService chatMemoryService;
    private final RagProperties ragProperties;
    private final MeterRegistry meterRegistry;

    /**
     * Output of the RAG pipeline.
     *
     * @param answer         generated (or fallback) answer
     * @param citations      source citations
     * @param context        chunks supplied to the LLM
     * @param usage          total token usage
     * @param latencyMs      end-to-end latency
     * @param retrievalQuery query used for retrieval (after optional rewrite)
     */
    public record RagResult(String answer, List<CitationDto> citations, List<ScoredChunk> context,
                            TokenUsageDto usage, long latencyMs, String retrievalQuery) { }

    /**
     * Answers a chat question using the session's conversation memory and persists the new turn.
     *
     * @param request chat request
     * @return grounded answer with citations
     */
    public ChatResponse chat(ChatRequest request) {
        String username = SecurityUtils.currentUsername();
        List<ChatMessage> history = chatMemoryService.getConversationMemory(request.sessionId(), username,
                ragProperties.chat().memoryTurns());
        RagResult result = generateAnswer(request.question(), history);
        chatMemoryService.saveTurn(request.sessionId(), username, request.question(), result.answer(),
                result.citations(), result.latencyMs(), result.usage());
        meterRegistry.counter("rag.questions").increment();
        meterRegistry.timer("rag.chat.latency").record(result.latencyMs(), TimeUnit.MILLISECONDS);
        return new ChatResponse(result.answer(), result.citations(), request.sessionId(), result.latencyMs(),
                result.usage(), !result.citations().isEmpty());
    }

    /**
     * Runs the stateless RAG pipeline (also used by the evaluation framework).
     *
     * @param question user question
     * @param history  previous conversation messages (may be empty)
     * @return RAG result
     */
    public RagResult generateAnswer(String question, List<ChatMessage> history) {
        long began = System.currentTimeMillis();
        TokenUsageDto usage = TokenUsageDto.empty();

        String retrievalQuery = question;
        if (!history.isEmpty() && ragProperties.chat().queryRewrite()) {
            LlmService.LlmResult rewrite = llmService.chat(promptBuilder.buildRewritePrompt(question, history),
                    UsageEventType.QUERY_REWRITE);
            usage = usage.plus(rewrite.usage());
            if (!rewrite.text().isBlank() && rewrite.text().length() <= MAX_REWRITE_LENGTH) {
                retrievalQuery = rewrite.text();
            }
        }

        double minScore = ragProperties.retrieval().minScore();
        List<ScoredChunk> context = hybridSearchService
                .search(retrievalQuery, ragProperties.retrieval().topK(), SearchMode.HYBRID, null).stream()
                .filter(c -> c.score() >= minScore)
                .toList();
        log.debug("Retrieved {} context chunks for query (min score {})", context.size(), minScore);

        if (context.isEmpty()) {
            // Nothing relevant: answer deterministically without spending LLM tokens
            return new RagResult(PromptBuilder.NO_ANSWER, List.of(), context, usage,
                    System.currentTimeMillis() - began, retrievalQuery);
        }

        LlmService.LlmResult completion = llmService.chat(
                promptBuilder.buildRagPrompt(question, context, history), UsageEventType.CHAT_COMPLETION);
        usage = usage.plus(completion.usage());
        String answer = completion.text().isBlank() ? PromptBuilder.NO_ANSWER : completion.text();
        List<CitationDto> citations = citationService.extractCitations(answer, context);
        return new RagResult(answer, citations, context, usage, System.currentTimeMillis() - began, retrievalQuery);
    }
}
