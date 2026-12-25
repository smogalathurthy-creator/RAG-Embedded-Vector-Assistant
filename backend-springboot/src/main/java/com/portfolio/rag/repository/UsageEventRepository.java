package com.portfolio.rag.repository;

import com.portfolio.rag.model.UsageEventEntity;
import com.portfolio.rag.model.UsageEventType;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

/** Persistence for {@link UsageEventEntity}. */
public interface UsageEventRepository extends MongoRepository<UsageEventEntity, String> {

    /**
     * @param type event type
     * @return number of events of the given type
     */
    long countByType(UsageEventType type);

    /**
     * @param from inclusive lower bound
     * @return events since {@code from}
     */
    List<UsageEventEntity> findByTimestampAfter(Instant from);
}
