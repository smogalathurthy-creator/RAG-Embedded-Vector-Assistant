package com.portfolio.rag.evaluation;

import com.portfolio.rag.TestFixtures;
import com.portfolio.rag.dto.EvaluationCaseDto;
import com.portfolio.rag.dto.EvaluationRunRequest;
import com.portfolio.rag.dto.EvaluationSummaryDto;
import com.portfolio.rag.dto.TokenUsageDto;
import com.portfolio.rag.mapper.EvaluationMapper;
import com.portfolio.rag.repository.EvaluationResultRepository;
import com.portfolio.rag.service.AuditService;
import com.portfolio.rag.service.RagService;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.List;
import java.util.OptionalDouble;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EvaluationServiceTest {

    private final RagService rag = mock(RagService.class);
    private final LlmJudge judge = mock(LlmJudge.class);
    private final EvaluationDatasetLoader loader = mock(EvaluationDatasetLoader.class);
    private final EvaluationResultRepository repo = mock(EvaluationResultRepository.class);
    private final EvaluationService service = new EvaluationService(rag, judge, loader, repo, new EvaluationMapper(),
            mock(AuditService.class), TestFixtures.ragProperties(), mock(MongoTemplate.class));

    private final EvaluationCaseDto testCase = new EvaluationCaseDto("1", "How many PTO days?",
            "Employees receive 15 PTO days annually.", List.of("HRPolicy.txt"));

    private void stubRag() {
        when(rag.generateAnswer(anyString(), any())).thenReturn(new RagService.RagResult(
                "Employees receive 15 PTO days annually [1].", List.of(),
                List.of(TestFixtures.scored("c1", "HRPolicy.txt", 1, "Employees receive 15 PTO days annually.", 0.8)),
                TokenUsageDto.empty(), 120, "How many PTO days?"));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void runsBundledDatasetWithHeuristicMetrics() {
        stubRag();
        when(loader.load()).thenReturn(List.of(testCase));

        EvaluationSummaryDto summary = service.runEvaluation(new EvaluationRunRequest(null, false));

        assertThat(summary.totalCases()).isEqualTo(1);
        assertThat(summary.avgContextRecall()).isEqualTo(1d);
        assertThat(summary.avgContextPrecision()).isEqualTo(1d);
        assertThat(summary.avgFaithfulness()).isEqualTo(1d);
        assertThat(summary.results().getFirst().judge()).isEqualTo("heuristic");
        assertThat(summary.results().getFirst().retrievedSources()).containsExactly("HRPolicy.txt p.1");
        verify(judge, never()).faithfulness(any(), any(), any());
    }

    @Test
    void usesLlmJudgeWhenEnabled() {
        stubRag();
        when(judge.faithfulness(any(), any(), any())).thenReturn(OptionalDouble.of(0.9));
        when(judge.relevance(any(), any(), any())).thenReturn(OptionalDouble.of(0.8));

        EvaluationSummaryDto summary = service.runEvaluation(new EvaluationRunRequest(List.of(testCase), true));

        assertThat(summary.results().getFirst().judge()).isEqualTo("llm");
        assertThat(summary.avgFaithfulness()).isEqualTo(0.9);
        assertThat(summary.avgRelevance()).isEqualTo(0.8);
    }
}
