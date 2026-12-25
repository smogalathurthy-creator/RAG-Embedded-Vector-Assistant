package com.portfolio.rag;

import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.model.DocumentChunkEntity;
import com.portfolio.rag.vector.ScoredChunk;

import java.util.List;

/** Shared test data builders. */
public final class TestFixtures {

    private TestFixtures() {
    }

    public static RagProperties ragProperties() {
        return new RagProperties(
                new RagProperties.Storage("target/test-uploads", List.of("pdf", "docx", "txt")),
                new RagProperties.Chunking(500, 100),
                new RagProperties.Embedding(2),
                new RagProperties.Retrieval(5, 100, 0.45, 0.7, 0.3, true),
                new RagProperties.Atlas("chunk_vector_index", "chunk_text_index", false),
                new RagProperties.Chat(6, true),
                new RagProperties.Evaluation("classpath:evaluation/evaluation-test-data.json", false));
    }

    public static DocumentChunkEntity chunk(String id, String doc, int page, String text) {
        return DocumentChunkEntity.builder().id(id).documentId("doc-" + doc).sourceDocument(doc)
                .pageNumber(page).chunkText(text).build();
    }

    public static ScoredChunk scored(String id, String doc, int page, String text, double score) {
        return new ScoredChunk(chunk(id, doc, page, text), score, 0, score);
    }
}
