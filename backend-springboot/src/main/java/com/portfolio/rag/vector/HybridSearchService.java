package com.portfolio.rag.vector;

import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.dto.SearchMode;
import com.portfolio.rag.service.EmbeddingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hybrid retrieval combining Atlas Vector Search (semantic) and Atlas Search (lexical).
 *
 * <pre>
 * score = (vectorWeight x vectorScore) + (keywordWeight x keywordScore)      default 0.7 / 0.3
 * </pre>
 *
 * <p>{@code vectorScore} is the Atlas cosine score in [0, 1]. Lucene keyword scores are unbounded, so they are
 * max-normalised to [0, 1] within the candidate set before fusion. A chunk found by only one retriever gets
 * 0 for the other component.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HybridSearchService {

    /** Each retriever over-fetches so fusion can promote chunks found by both. */
    static final int CANDIDATE_MULTIPLIER = 4;
    static final int MIN_CANDIDATES = 20;

    private final VectorSearchService vectorSearchService;
    private final KeywordSearchService keywordSearchService;
    private final EmbeddingService embeddingService;
    private final RagProperties ragProperties;

    /**
     * Runs retrieval in the requested mode.
     *
     * @param query       user query
     * @param topK        results to return
     * @param mode        retrieval mode
     * @param documentIds optional document filter
     * @return ranked chunks
     */
    public List<ScoredChunk> search(String query, int topK, SearchMode mode, List<String> documentIds) {
        int candidates = Math.max(topK * CANDIDATE_MULTIPLIER, MIN_CANDIDATES);
        return switch (mode) {
            case VECTOR -> vectorSearchService.semanticSearch(query, topK, documentIds);
            case KEYWORD -> normalizeKeyword(keywordSearchService.keywordSearch(query, topK, documentIds));
            case HYBRID -> hybridSearch(query, topK, candidates, documentIds);
        };
    }

    /**
     * Hybrid retrieval with the configured weights.
     *
     * @param query       user query
     * @param topK        results to return
     * @param candidates  candidates fetched from each retriever
     * @param documentIds optional document filter
     * @return fused ranking
     */
    public List<ScoredChunk> hybridSearch(String query, int topK, int candidates, List<String> documentIds) {
        List<Double> queryVector = embeddingService.createEmbedding(query);
        List<ScoredChunk> vectorResults = vectorSearchService.topKSearch(queryVector, candidates, documentIds);
        List<ScoredChunk> keywordResults = keywordSearchService.keywordSearch(query, candidates, documentIds);
        log.debug("Hybrid candidates vector={} keyword={}", vectorResults.size(), keywordResults.size());
        return fuse(vectorResults, keywordResults, ragProperties.retrieval().vectorWeight(),
                ragProperties.retrieval().keywordWeight(), topK);
    }

    /**
     * Weighted score fusion. Pure function for testability.
     *
     * @param vectorResults  vector retrieval results
     * @param keywordResults keyword retrieval results (raw scores)
     * @param vectorWeight   weight for vector score
     * @param keywordWeight  weight for normalised keyword score
     * @param topK           results to return
     * @return fused ranking, highest score first
     */
    public static List<ScoredChunk> fuse(List<ScoredChunk> vectorResults, List<ScoredChunk> keywordResults,
                                         double vectorWeight, double keywordWeight, int topK) {
        Map<String, double[]> scores = new LinkedHashMap<>();
        Map<String, ScoredChunk> chunks = new LinkedHashMap<>();
        for (ScoredChunk v : vectorResults) {
            String id = v.chunk().getId();
            chunks.putIfAbsent(id, v);
            scores.computeIfAbsent(id, k -> new double[2])[0] = v.vectorScore();
        }
        for (ScoredChunk k : normalizeKeyword(keywordResults)) {
            String id = k.chunk().getId();
            chunks.putIfAbsent(id, k);
            scores.computeIfAbsent(id, key -> new double[2])[1] = k.keywordScore();
        }
        return scores.entrySet().stream()
                .map(e -> {
                    double v = e.getValue()[0];
                    double kw = e.getValue()[1];
                    return new ScoredChunk(chunks.get(e.getKey()).chunk(), v, kw, vectorWeight * v + keywordWeight * kw);
                })
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(topK)
                .toList();
    }

    /**
     * Max-normalises keyword scores into [0, 1].
     *
     * @param results raw keyword results
     * @return normalised results (score == keywordScore)
     */
    static List<ScoredChunk> normalizeKeyword(List<ScoredChunk> results) {
        double max = results.stream().mapToDouble(ScoredChunk::keywordScore).max().orElse(0d);
        if (max <= 0) {
            return results;
        }
        return results.stream()
                .map(r -> ScoredChunk.keyword(r.chunk(), r.keywordScore() / max))
                .toList();
    }
}
