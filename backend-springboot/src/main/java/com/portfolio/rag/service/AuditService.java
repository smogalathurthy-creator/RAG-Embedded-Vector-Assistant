package com.portfolio.rag.service;

import com.portfolio.rag.config.CorrelationIdFilter;
import com.portfolio.rag.model.AuditEventEntity;
import com.portfolio.rag.repository.AuditEventRepository;
import com.portfolio.rag.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Writes an append-only audit trail (MongoDB {@code audit_events} + structured log line) for
 * authentication and data-changing operations. Audit failures never break the business operation.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    public static final String SUCCESS = "SUCCESS";
    public static final String FAILURE = "FAILURE";

    private final AuditEventRepository auditEventRepository;

    /**
     * Records an audit event for the current user.
     *
     * @param action       e.g. DOCUMENT_UPLOAD
     * @param resourceType e.g. DOCUMENT
     * @param resourceId   affected resource id (nullable)
     * @param outcome      {@link #SUCCESS} or {@link #FAILURE}
     * @param details      non-sensitive details
     */
    public void record(String action, String resourceType, String resourceId, String outcome, String details) {
        recordFor(SecurityUtils.currentUsername(), action, resourceType, resourceId, outcome, details);
    }

    /**
     * Records an audit event for an explicit user (used for login attempts before authentication).
     *
     * @param username     acting user
     * @param action       action
     * @param resourceType resource type
     * @param resourceId   resource id
     * @param outcome      outcome
     * @param details      non-sensitive details
     */
    public void recordFor(String username, String action, String resourceType, String resourceId, String outcome,
                          String details) {
        AuditEventEntity event = AuditEventEntity.builder()
                .action(action).resourceType(resourceType).resourceId(resourceId)
                .username(username).outcome(outcome).details(details)
                .correlationId(MDC.get(CorrelationIdFilter.MDC_KEY))
                .timestamp(Instant.now())
                .build();
        log.info("AUDIT action={} resourceType={} resourceId={} user={} outcome={}",
                action, resourceType, resourceId, username, outcome);
        try {
            auditEventRepository.save(event);
        } catch (RuntimeException ex) {
            log.error("Failed to persist audit event action={} resourceId={}", action, resourceId, ex);
        }
    }
}
