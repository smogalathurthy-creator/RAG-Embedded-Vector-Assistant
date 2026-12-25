package com.portfolio.rag.service;

import com.portfolio.rag.TestFixtures;
import com.portfolio.rag.dto.CitationDto;
import com.portfolio.rag.mapper.ChunkMapper;
import com.portfolio.rag.vector.ScoredChunk;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CitationServiceTest {

    private final CitationService service = new CitationService(new ChunkMapper());

    private final List<ScoredChunk> context = List.of(
            TestFixtures.scored("c1", "HRPolicy.pdf", 12, "Employees receive 15 PTO days annually.", 0.9),
            TestFixtures.scored("c2", "HRPolicy.pdf", 12, "PTO requests 14 days in advance.", 0.8),
            TestFixtures.scored("c3", "Travel.pdf", 3, "Meal allowance 75 USD.", 0.6));

    @Test
    void returnsOnlyReferencedSourcesDeduplicatedByPage() {
        List<CitationDto> citations = service.extractCitations("Employees receive 15 PTO days [1][2].", context);
        assertThat(citations).hasSize(1);
        assertThat(citations.getFirst().document()).isEqualTo("HRPolicy.pdf");
        assertThat(citations.getFirst().page()).isEqualTo(12);
        assertThat(citations.getFirst().score()).isEqualTo(0.9);
    }

    @Test
    void fallsBackToAllContextWhenNoMarkers() {
        assertThat(service.extractCitations("Employees receive 15 PTO days.", context))
                .extracting(CitationDto::document).containsExactly("HRPolicy.pdf", "Travel.pdf");
    }

    @Test
    void ignoresOutOfRangeMarkers() {
        assertThat(service.extractCitations("See [3] and [9].", context))
                .extracting(CitationDto::document).containsExactly("Travel.pdf");
    }

    @Test
    void refusalHasNoCitations() {
        assertThat(service.extractCitations(PromptBuilder.NO_ANSWER, context)).isEmpty();
    }
}
