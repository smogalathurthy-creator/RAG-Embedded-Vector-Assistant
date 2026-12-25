package com.portfolio.rag.controller;

import com.portfolio.rag.dto.SearchRequest;
import com.portfolio.rag.dto.SearchResponse;
import com.portfolio.rag.service.SearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Retrieval endpoint (vector, keyword or hybrid).
 */
@RestController
@RequestMapping("/api/search")
@RequiredArgsConstructor
@Tag(name = "Search", description = "Atlas Vector Search, Atlas Search and hybrid retrieval")
public class SearchController {

    private final SearchService searchService;

    /**
     * @param request search request
     * @return retrieved chunks and scores
     */
    @PostMapping
    @Operation(summary = "Retrieve relevant chunks")
    public SearchResponse search(@Valid @RequestBody SearchRequest request) {
        return searchService.search(request);
    }
}
