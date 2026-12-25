package com.portfolio.rag.repository;

import com.portfolio.rag.model.ChatHistoryEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

/** Persistence for {@link ChatHistoryEntity}. Conversations are always scoped to the owning user. */
public interface ChatHistoryRepository extends MongoRepository<ChatHistoryEntity, String> {

    /**
     * @param sessionId chat session
     * @param username  owner
     * @return full history in chronological order
     */
    List<ChatHistoryEntity> findBySessionIdAndUsernameOrderByTimestampAsc(String sessionId, String username);

    /**
     * @param sessionId chat session
     * @param username  owner
     * @param pageable  page (used to limit to the latest N turns)
     * @return latest turns, newest first
     */
    List<ChatHistoryEntity> findBySessionIdAndUsernameOrderByTimestampDesc(String sessionId, String username,
                                                                           Pageable pageable);

    /**
     * @param sessionId chat session
     * @param username  owner
     * @return deleted count
     */
    long deleteBySessionIdAndUsername(String sessionId, String username);

    /**
     * @param from inclusive lower bound
     * @return turns since {@code from}
     */
    List<ChatHistoryEntity> findByTimestampAfter(Instant from);
}
