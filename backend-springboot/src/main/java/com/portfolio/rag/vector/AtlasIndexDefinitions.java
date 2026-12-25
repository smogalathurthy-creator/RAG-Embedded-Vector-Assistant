package com.portfolio.rag.vector;

import org.bson.Document;

import java.util.List;

/**
 * Atlas Search and Atlas Vector Search index definitions for the {@code document_chunks} collection.
 * Identical JSON versions are in {@code docs/atlas/}.
 */
public final class AtlasIndexDefinitions {

    public static final String CHUNK_COLLECTION = "document_chunks";

    private AtlasIndexDefinitions() {
    }

    /**
     * @param dimensions embedding dimensions (384 for all-MiniLM-L6-v2)
     * @return vector index definition with a documentId pre-filter
     */
    public static Document vectorIndex(int dimensions) {
        return new Document("fields", List.of(
                new Document("type", "vector")
                        .append("path", "embedding")
                        .append("numDimensions", dimensions)
                        .append("similarity", "cosine"),
                new Document("type", "filter").append("path", "documentId"),
                new Document("type", "filter").append("path", "sourceDocument")));
    }

    /**
     * Reads {@code numDimensions} of the vector field from an index description returned by
     * {@code listSearchIndexes} (uses {@code latestDefinition}).
     *
     * @param indexDescription index description document
     * @return configured dimensions, or {@code null} when unavailable
     */
    public static Integer vectorDimensions(Document indexDescription) {
        Document definition = indexDescription == null ? null : indexDescription.get("latestDefinition", Document.class);
        if (definition == null) {
            return null;
        }
        List<?> fields = definition.get("fields", List.class);
        if (fields == null) {
            return null;
        }
        for (Object field : fields) {
            if (field instanceof Document doc && "vector".equals(doc.getString("type"))
                    && doc.get("numDimensions") instanceof Number dims) {
                return dims.intValue();
            }
        }
        return null;
    }

    /**
     * @return Lucene full-text index definition for keyword retrieval
     */
    public static Document searchIndex() {
        return new Document("mappings", new Document("dynamic", false)
                .append("fields", new Document()
                        .append("chunkText", new Document("type", "string").append("analyzer", "lucene.english"))
                        .append("sourceDocument", new Document("type", "string").append("analyzer", "lucene.keyword"))
                        .append("documentId", new Document("type", "token"))));
    }
}
