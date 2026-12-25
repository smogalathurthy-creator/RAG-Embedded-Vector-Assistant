package com.portfolio.rag.vector;

import com.mongodb.MongoException;
import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.model.DocumentChunkEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Lexical retrieval using MongoDB Atlas Search ({@code $search}, Lucene BM25), with an in-application BM25
 * fallback for environments without Atlas Search.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KeywordSearchService {

    private final MongoTemplate mongoTemplate;
    private final RagProperties ragProperties;

    /**
     * @param query       keyword query
     * @param limit       number of results
     * @param documentIds optional document filter
     * @return chunks with raw (un-normalised) keyword scores, best first
     */
    public List<ScoredChunk> keywordSearch(String query, int limit, List<String> documentIds) {
        List<Document> pipeline = AtlasQueryBuilder.keywordSearch(ragProperties.atlas().searchIndexName(), query,
                limit, documentIds);
        try {
            List<ScoredChunk> results = new ArrayList<>();
            mongoTemplate.getCollection(AtlasIndexDefinitions.CHUNK_COLLECTION).aggregate(pipeline)
                    .forEach(doc -> results.add(ScoredChunk.keyword(
                            mongoTemplate.getConverter().read(DocumentChunkEntity.class, doc),
                            VectorSearchService.score(doc))));
            if (results.isEmpty() && ragProperties.retrieval().fallbackEnabled()) {
                return fallbackSearch(query, limit, documentIds);
            }
            return results;
        } catch (MongoException | DataAccessException ex) {
            if (!ragProperties.retrieval().fallbackEnabled()) {
                throw ex;
            }
            log.warn("Atlas $search unavailable ({}); using in-application BM25 fallback", ex.getMessage());
            return fallbackSearch(query, limit, documentIds);
        }
    }

    /** In-application BM25 over stored chunks (development / test fallback). */
    List<ScoredChunk> fallbackSearch(String query, int limit, List<String> documentIds) {
        Query q = VectorSearchService.filterQuery(documentIds).limit(VectorSearchService.FALLBACK_SCAN_LIMIT);
        q.fields().exclude("embedding");
        List<DocumentChunkEntity> chunks = mongoTemplate.find(q, DocumentChunkEntity.class);
        List<Double> scores = KeywordScorer.bm25(query, chunks.stream().map(DocumentChunkEntity::getChunkText).toList());
        return IntStream.range(0, chunks.size())
                .filter(i -> scores.get(i) > 0)
                .mapToObj(i -> ScoredChunk.keyword(chunks.get(i), scores.get(i)))
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(limit)
                .toList();
    }
}
