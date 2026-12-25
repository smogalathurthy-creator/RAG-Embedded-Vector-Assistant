package com.portfolio.rag.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * One question/answer turn of a chat session. Also serves as the audit trail for AI answers.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "chat_history")
@CompoundIndex(name = "session_ts", def = "{'sessionId': 1, 'timestamp': 1}")
public class ChatHistoryEntity {

    @Id
    private String id;

    private String sessionId;

    private String question;

    private String answer;

    @Indexed
    private Instant timestamp;

    private String username;

    private List<Citation> citations;

    private long responseTimeMs;

    private int promptTokens;

    private int completionTokens;
}
