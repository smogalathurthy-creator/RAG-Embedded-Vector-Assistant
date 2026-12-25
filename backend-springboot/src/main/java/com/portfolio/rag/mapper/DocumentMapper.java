package com.portfolio.rag.mapper;

import com.portfolio.rag.dto.DocumentResponse;
import com.portfolio.rag.model.DocumentEntity;
import org.springframework.stereotype.Component;

/** Maps document entities to API DTOs. */
@Component
public class DocumentMapper {

    /**
     * @param entity document entity
     * @return API representation
     */
    public DocumentResponse toResponse(DocumentEntity entity) {
        return new DocumentResponse(entity.getId(), entity.getDocumentName(), entity.getUploadDate(),
                entity.getUploadedBy(), entity.getContentType(), entity.getSizeBytes(), entity.getStatus(),
                entity.getChunkCount(), entity.getPageCount(), entity.getErrorMessage());
    }
}
