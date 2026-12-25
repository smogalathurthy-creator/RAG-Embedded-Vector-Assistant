package com.portfolio.rag.vector;

import com.mongodb.MongoException;
import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.model.DocumentChunkEntity;
import com.portfolio.rag.service.EmbeddingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Semantic retrieval using MongoDB Atlas Vector Search ({@code $vectorSearch}).
 *
 * <p>When Atlas Vector Search is not available (plain MongoDB) or the index is still building, an exact
 * in-application cosine similarity scan is used if {@code rag.retrieval.fallback-enabled=true}.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VectorSearchService {

    /** Upper bound for the in-application fallback scan to protect memory. */
    static final int FALLBACK_SCAN_LIMIT = 20_000;

    private final MongoTemplate mongoTemplate;
    private final EmbeddingService embeddingService;
    private final RagProperties ragProperties;

    /**
     * Embeds the query text and returns the most similar chunks.
     *
     * @param query       natural language query
     * @param topK        number of results
     * @param documentIds optional document filter
     * @return chunks ordered by similarity
     */
    public List<ScoredChunk> semanticSearch(String query, int topK, List<String> documentIds) {
        return topKSearch(embeddingService.createEmbedding(query), topK, documentIds);
    }

    /**
     * Returns the top-k chunks whose similarity is at least {@code minScore}.
     *
     * @param queryVector query embedding
     * @param topK        number of results
     * @param minScore    minimum Atlas cosine score (0..1)
     * @param documentIds optional document filter
     * @return filtered chunks ordered by similarity
     */
    public List<ScoredChunk> similaritySearch(List<Double> queryVector, int topK, double minScore,
                                              List<String> documentIds) {
        return topKSearch(queryVector, topK, documentIds).stream()
                .filter(c -> c.vectorScore() >= minScore)
                .toList();
    }

    /**
     * Approximate nearest neighbour search with Atlas Vector Search.
     *
     * @param queryVector query embedding
     * @param topK        number of results
     * @param documentIds optional document filter
     * @return chunks ordered by similarity
     */
    public List<ScoredChunk> topKSearch(List<Double> queryVector, int topK, List<String> documentIds) {
        List<Document> pipeline = AtlasQueryBuilder.vectorSearch(ragProperties.atlas().vectorIndexName(),
                queryVector, ragProperties.retrieval().numCandidates(), topK, documentIds);
        try {
            List<ScoredChunk> results = new ArrayList<>();
            mongoTemplate.getCollection(AtlasIndexDefinitions.CHUNK_COLLECTION).aggregate(pipeline)
                    .forEach(doc -> results.add(ScoredChunk.vector(toEntity(doc), score(doc))));
            if (results.isEmpty() && ragProperties.retrieval().fallbackEnabled() && hasChunks(documentIds)) {
                log.debug("Atlas vector search returned no results (index may be building); using fallback");
                return fallbackSearch(queryVector, topK, documentIds);
            }
            return results;
        } catch (MongoException | DataAccessException ex) {
            if (!ragProperties.retrieval().fallbackEnabled()) {
                throw ex;
            }
            log.warn("Atlas $vectorSearch unavailable ({}); using in-application cosine fallback", ex.getMessage());
            return fallbackSearch(queryVector, topK, documentIds);
        }
    }

    /** Exact cosine similarity scan (development / test fallback). */
    List<ScoredChunk> fallbackSearch(List<Double> queryVector, int topK, List<String> documentIds) {
        Query query = filterQuery(documentIds).limit(FALLBACK_SCAN_LIMIT);
        return mongoTemplate.find(query, DocumentChunkEntity.class).stream()
                .map(chunk -> {
                    double score = VectorMath.atlasCosineScore(VectorMath.cosine(queryVector, chunk.getEmbedding()));
                    chunk.setEmbedding(null);
                    return ScoredChunk.vector(chunk, score);
                })
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(topK)
                .toList();
    }

    private boolean hasChunks(List<String> documentIds) {
        return mongoTemplate.exists(filterQuery(documentIds), DocumentChunkEntity.class);
    }

    static Query filterQuery(List<String> documentIds) {
        Query query = new Query().with(Sort.by("documentId", "chunkIndex"));
        if (documentIds != null && !documentIds.isEmpty()) {
            query.addCriteria(Criteria.where("documentId").in(documentIds));
        }
        return query;
    }

    private DocumentChunkEntity toEntity(Document doc) {
        return mongoTemplate.getConverter().read(DocumentChunkEntity.class, doc);
    }

    static double score(Document doc) {
        Object value = doc.get("score");
        return value instanceof Number n ? n.doubleValue() : 0d;
    }
}
