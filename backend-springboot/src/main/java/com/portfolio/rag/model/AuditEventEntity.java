package com.portfolio.rag.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Immutable audit-trail record for security relevant and data-changing operations. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "audit_events")
public class AuditEventEntity {

    @Id
    private String id;

    private String action;

    private String resourceType;

    private String resourceId;

    private String username;

    private String outcome;

    private String details;

    private String correlationId;

    @Indexed
    private Instant timestamp;
}
