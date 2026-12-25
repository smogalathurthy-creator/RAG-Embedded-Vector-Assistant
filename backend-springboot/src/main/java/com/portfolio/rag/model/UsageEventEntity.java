package com.portfolio.rag.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Persisted token / latency record for every chat and embedding call, powering the monitoring dashboard. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "usage_events")
public class UsageEventEntity {

    @Id
    private String id;

    private UsageEventType type;

    private String model;

    private int inputTokens;

    private int outputTokens;

    private int totalTokens;

    private long latencyMs;

    /** Number of items (texts) processed, e.g. embedding batch size. */
    private int itemCount;

    @Indexed
    private Instant timestamp;
}
