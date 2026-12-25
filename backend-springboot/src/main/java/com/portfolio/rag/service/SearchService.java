package com.portfolio.rag.service;

import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.dto.RetrievedChunkDto;
import com.portfolio.rag.dto.SearchRequest;
import com.portfolio.rag.dto.SearchResponse;
import com.portfolio.rag.mapper.ChunkMapper;
import com.portfolio.rag.vector.HybridSearchService;
import com.portfolio.rag.vector.ScoredChunk;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Application service behind {@code POST /api/search}.
 */
@Service
@RequiredArgsConstructor
public class SearchService {

    private final HybridSearchService hybridSearchService;
    private final ChunkMapper chunkMapper;
    private final RagProperties ragProperties;
    private final MeterRegistry meterRegistry;

    /**
     * @param request search request
     * @return retrieved chunks and scores
     */
    public SearchResponse search(SearchRequest request) {
        long began = System.currentTimeMillis();
        int topK = request.topK() == null ? ragProperties.retrieval().topK() : request.topK();
        List<ScoredChunk> results = hybridSearchService.search(request.query(), topK, request.effectiveMode(),
                request.documentIds());
        List<RetrievedChunkDto> chunks = results.stream().map(chunkMapper::toDto).toList();
        meterRegistry.counter("rag.search.requests", "mode", request.effectiveMode().name()).increment();
        return new SearchResponse(chunks, chunks.stream().map(RetrievedChunkDto::score).toList(),
                request.effectiveMode(), System.currentTimeMillis() - began);
    }
}
