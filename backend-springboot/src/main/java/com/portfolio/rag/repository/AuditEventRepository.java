package com.portfolio.rag.repository;

import com.portfolio.rag.model.AuditEventEntity;
import org.springframework.data.mongodb.repository.MongoRepository;

/** Append-only persistence for {@link AuditEventEntity}. */
public interface AuditEventRepository extends MongoRepository<AuditEventEntity, String> {
}
