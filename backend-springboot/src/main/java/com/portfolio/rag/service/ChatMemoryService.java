package com.portfolio.rag.service;

import com.portfolio.rag.dto.ChatHistoryDto;
import com.portfolio.rag.dto.ChatSessionDto;
import com.portfolio.rag.dto.CitationDto;
import com.portfolio.rag.dto.TokenUsageDto;
import com.portfolio.rag.mapper.ChatMapper;
import com.portfolio.rag.mapper.ChunkMapper;
import com.portfolio.rag.model.ChatHistoryEntity;
import com.portfolio.rag.repository.ChatHistoryRepository;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Persistent, per-user multi-turn conversation memory backed by MongoDB.
 */
@Service
@RequiredArgsConstructor
public class ChatMemoryService {

    private static final int TITLE_LENGTH = 80;

    private final ChatHistoryRepository chatHistoryRepository;
    private final ChatMapper chatMapper;
    private final ChunkMapper chunkMapper;
    private final MongoTemplate mongoTemplate;

    /**
     * Persists a question / answer turn.
     *
     * @param sessionId      session id
     * @param username       owner
     * @param question       user question
     * @param answer         AI answer
     * @param citations      citations returned to the user
     * @param responseTimeMs end-to-end latency
     * @param usage          token usage
     * @return saved entity
     */
    public ChatHistoryEntity saveTurn(String sessionId, String username, String question, String answer,
                                      List<CitationDto> citations, long responseTimeMs, TokenUsageDto usage) {
        return chatHistoryRepository.save(ChatHistoryEntity.builder()
                .sessionId(sessionId)
                .username(username)
                .question(question)
                .answer(answer)
                .citations(citations.stream().map(chunkMapper::toModel).toList())
                .responseTimeMs(responseTimeMs)
                .promptTokens((int) usage.inputTokens())
                .completionTokens((int) usage.outputTokens())
                .timestamp(Instant.now())
                .build());
    }

    /**
     * Loads the latest turns as LangChain4j messages in chronological order.
     *
     * @param sessionId session id
     * @param username  owner
     * @param maxTurns  maximum turns
     * @return alternating user / AI messages
     */
    public List<ChatMessage> getConversationMemory(String sessionId, String username, int maxTurns) {
        if (maxTurns <= 0) {
            return List.of();
        }
        List<ChatHistoryEntity> latest = new ArrayList<>(chatHistoryRepository
                .findBySessionIdAndUsernameOrderByTimestampDesc(sessionId, username, PageRequest.of(0, maxTurns)));
        java.util.Collections.reverse(latest);
        List<ChatMessage> messages = new ArrayList<>(latest.size() * 2);
        for (ChatHistoryEntity turn : latest) {
            messages.add(UserMessage.from(turn.getQuestion()));
            messages.add(AiMessage.from(turn.getAnswer()));
        }
        return messages;
    }

    /**
     * @param sessionId session id
     * @param username  owner
     * @return full conversation history
     */
    public List<ChatHistoryDto> getHistory(String sessionId, String username) {
        return chatHistoryRepository.findBySessionIdAndUsernameOrderByTimestampAsc(sessionId, username).stream()
                .map(chatMapper::toDto)
                .toList();
    }

    /**
     * Lists the user's sessions (most recent first) using a MongoDB aggregation.
     *
     * @param username owner
     * @param limit    max sessions
     * @return session summaries
     */
    public List<ChatSessionDto> listSessions(String username, int limit) {
        List<Document> pipeline = List.of(
                new Document("$match", new Document("username", username)),
                new Document("$sort", new Document("timestamp", 1)),
                new Document("$group", new Document("_id", "$sessionId")
                        .append("title", new Document("$first", "$question"))
                        .append("turns", new Document("$sum", 1))
                        .append("lastActivity", new Document("$max", "$timestamp"))),
                new Document("$sort", new Document("lastActivity", -1)),
                new Document("$limit", limit));
        List<ChatSessionDto> sessions = new ArrayList<>();
        mongoTemplate.getCollection("chat_history").aggregate(pipeline).forEach(doc -> {
            String title = doc.getString("title");
            Date last = doc.getDate("lastActivity");
            sessions.add(new ChatSessionDto(doc.getString("_id"),
                    title != null && title.length() > TITLE_LENGTH ? title.substring(0, TITLE_LENGTH) + "..." : title,
                    ((Number) doc.get("turns")).longValue(), last == null ? null : last.toInstant()));
        });
        return sessions;
    }

    /**
     * @param sessionId session id
     * @param username  owner
     * @return deleted turns
     */
    public long clearSession(String sessionId, String username) {
        return chatHistoryRepository.deleteBySessionIdAndUsername(sessionId, username);
    }
}
