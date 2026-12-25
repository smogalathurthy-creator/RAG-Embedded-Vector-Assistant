package com.portfolio.rag.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Metadata for an uploaded source document. The text itself lives in {@link DocumentChunkEntity}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "documents")
public class DocumentEntity {

    @Id
    private String id;

    @Indexed
    private String documentName;

    /** Location of the original file in the configured storage volume. */
    private String filePath;

    @Indexed
    private Instant uploadDate;

    private String uploadedBy;

    private String contentType;

    private long sizeBytes;

    /** SHA-256 of the file content, used to reject duplicate uploads. */
    @Indexed(unique = true)
    private String checksum;

    private DocumentStatus status;

    private int chunkCount;

    private int pageCount;

    private String errorMessage;
}
