package com.portfolio.rag.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * A retrievable chunk of a document together with its embedding vector.
 *
 * <p>The {@code embedding} field is indexed by the Atlas Vector Search index and {@code chunkText} by the
 * Atlas Search (Lucene) index. See {@code docs/atlas/*.json}.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "document_chunks")
public class DocumentChunkEntity {

    @Id
    private String id;

    @Indexed
    private String documentId;

    private int chunkIndex;

    private String chunkText;

    /** all-MiniLM-L6-v2 vector (384 dimensions). Excluded from toString to keep logs readable. */
    @ToString.Exclude
    private List<Double> embedding;

    private int pageNumber;

    private String sourceDocument;

    private Instant createdDate;
}
