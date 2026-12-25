package com.portfolio.rag.repository;

import com.portfolio.rag.model.DocumentEntity;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

/** Persistence for {@link DocumentEntity}. */
public interface DocumentRepository extends MongoRepository<DocumentEntity, String> {

    /**
     * @param checksum SHA-256 of the file content
     * @return document with identical content, if any
     */
    Optional<DocumentEntity> findByChecksum(String checksum);

    /**
     * @param sort ordering
     * @return all documents
     */
    List<DocumentEntity> findAllBy(Sort sort);
}
