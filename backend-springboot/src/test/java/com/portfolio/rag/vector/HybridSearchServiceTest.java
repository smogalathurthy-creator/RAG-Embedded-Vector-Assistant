package com.portfolio.rag.vector;

import com.portfolio.rag.TestFixtures;
import com.portfolio.rag.dto.SearchMode;
import com.portfolio.rag.service.EmbeddingService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HybridSearchServiceTest {

    @Test
    void fusesScoresWithWeightedFormula() {
        List<ScoredChunk> vector = List.of(
                ScoredChunk.vector(TestFixtures.chunk("a", "HR", 1, "a"), 0.9),
                ScoredChunk.vector(TestFixtures.chunk("b", "HR", 2, "b"), 0.8));
        List<ScoredChunk> keyword = List.of(
                ScoredChunk.keyword(TestFixtures.chunk("b", "HR", 2, "b"), 10.0),
                ScoredChunk.keyword(TestFixtures.chunk("c", "HR", 3, "c"), 5.0));

        List<ScoredChunk> fused = HybridSearchService.fuse(vector, keyword, 0.7, 0.3, 3);

        assertThat(fused).extracting(s -> s.chunk().getId()).containsExactly("b", "a", "c");
        assertThat(fused.get(0).score()).isCloseTo(0.7 * 0.8 + 0.3 * 1.0, within(1e-9));
        assertThat(fused.get(1).score()).isCloseTo(0.7 * 0.9, within(1e-9));
        assertThat(fused.get(2).score()).isCloseTo(0.3 * 0.5, within(1e-9));
        assertThat(fused.get(2).vectorScore()).isZero();
    }

    @Test
    void fuseLimitsToTopK() {
        List<ScoredChunk> vector = List.of(
                ScoredChunk.vector(TestFixtures.chunk("a", "HR", 1, "a"), 0.9),
                ScoredChunk.vector(TestFixtures.chunk("b", "HR", 1, "b"), 0.8));
        assertThat(HybridSearchService.fuse(vector, List.of(), 0.7, 0.3, 1)).hasSize(1);
    }

    @Test
    void hybridModeEmbedsQueryOnceAndQueriesBothRetrievers() {
        VectorSearchService vectorService = mock(VectorSearchService.class);
        KeywordSearchService keywordService = mock(KeywordSearchService.class);
        EmbeddingService embeddingService = mock(EmbeddingService.class);
        when(embeddingService.createEmbedding("pto")).thenReturn(List.of(0.1, 0.2));
        when(vectorService.topKSearch(any(), anyInt(), any()))
                .thenReturn(List.of(ScoredChunk.vector(TestFixtures.chunk("a", "HR", 1, "a"), 0.9)));
        when(keywordService.keywordSearch(anyString(), anyInt(), any())).thenReturn(List.of());

        HybridSearchService service = new HybridSearchService(vectorService, keywordService, embeddingService,
                TestFixtures.ragProperties());
        List<ScoredChunk> results = service.search("pto", 5, SearchMode.HYBRID, null);

        assertThat(results).hasSize(1);
        assertThat(results.getFirst().score()).isCloseTo(0.63, within(1e-9));
        verify(vectorService).topKSearch(List.of(0.1, 0.2), 20, null);
        verify(keywordService).keywordSearch("pto", 20, null);
    }

    @Test
    void keywordModeNormalisesScores() {
        KeywordSearchService keywordService = mock(KeywordSearchService.class);
        when(keywordService.keywordSearch("pto", 5, null)).thenReturn(List.of(
                ScoredChunk.keyword(TestFixtures.chunk("a", "HR", 1, "a"), 4.0),
                ScoredChunk.keyword(TestFixtures.chunk("b", "HR", 1, "b"), 2.0)));
        HybridSearchService service = new HybridSearchService(mock(VectorSearchService.class), keywordService,
                mock(EmbeddingService.class), TestFixtures.ragProperties());

        assertThat(service.search("pto", 5, SearchMode.KEYWORD, null))
                .extracting(ScoredChunk::score).containsExactly(1.0, 0.5);
    }
}
