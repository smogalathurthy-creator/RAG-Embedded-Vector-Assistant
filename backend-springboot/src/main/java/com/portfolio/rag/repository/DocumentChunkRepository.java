package com.portfolio.rag.repository;

import com.portfolio.rag.model.DocumentChunkEntity;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/** Persistence for {@link DocumentChunkEntity}. Vector / keyword queries live in the vector package. */
public interface DocumentChunkRepository extends MongoRepository<DocumentChunkEntity, String> {

    /**
     * @param documentId parent document id
     * @return chunks ordered by position
     */
    List<DocumentChunkEntity> findByDocumentIdOrderByChunkIndexAsc(String documentId);

    /**
     * @param documentId parent document id
     * @return number of deleted chunks
     */
    long deleteByDocumentId(String documentId);

    /**
     * @param documentId parent document id
     * @return chunk count for a document
     */
    long countByDocumentId(String documentId);
}
