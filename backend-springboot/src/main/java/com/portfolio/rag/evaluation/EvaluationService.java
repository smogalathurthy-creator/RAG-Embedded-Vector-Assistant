package com.portfolio.rag.evaluation;

import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.dto.EvaluationCaseDto;
import com.portfolio.rag.dto.EvaluationResultDto;
import com.portfolio.rag.dto.EvaluationRunRequest;
import com.portfolio.rag.dto.EvaluationSummaryDto;
import com.portfolio.rag.mapper.EvaluationMapper;
import com.portfolio.rag.model.EvaluationResultEntity;
import com.portfolio.rag.repository.EvaluationResultRepository;
import com.portfolio.rag.service.AuditService;
import com.portfolio.rag.service.RagService;
import com.portfolio.rag.vector.ScoredChunk;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * RAG evaluation framework.
 *
 * <p>Runs each test question through the live pipeline and scores:</p>
 * <ul>
 *   <li><b>Faithfulness</b> - are answer claims supported by retrieved context? (LLM judge, heuristic fallback)</li>
 *   <li><b>Relevance</b> - does the answer match the expected answer? (LLM judge, token F1 fallback)</li>
 *   <li><b>Context precision</b> - are relevant chunks ranked at the top? (rank-aware average precision)</li>
 *   <li><b>Context recall</b> - does the context contain the ground-truth facts? (term coverage)</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EvaluationService {

    private final RagService ragService;
    private final LlmJudge llmJudge;
    private final EvaluationDatasetLoader datasetLoader;
    private final EvaluationResultRepository resultRepository;
    private final EvaluationMapper evaluationMapper;
    private final AuditService auditService;
    private final RagProperties ragProperties;
    private final MongoTemplate mongoTemplate;

    /**
     * Executes an evaluation run.
     *
     * @param request optional custom cases / judge override
     * @return run summary with per-case results
     */
    public EvaluationSummaryDto runEvaluation(EvaluationRunRequest request) {
        List<EvaluationCaseDto> cases = request == null || request.cases() == null || request.cases().isEmpty()
                ? datasetLoader.load() : request.cases();
        boolean useJudge = request != null && request.useLlmJudge() != null
                ? request.useLlmJudge() : ragProperties.evaluation().useLlmJudge();
        String runId = "run-" + UUID.randomUUID().toString().substring(0, 8);
        log.info("Starting evaluation runId={} cases={} llmJudge={}", runId, cases.size(), useJudge);

        List<EvaluationResultEntity> results = new ArrayList<>();
        for (EvaluationCaseDto testCase : cases) {
            results.add(resultRepository.save(evaluateCase(runId, testCase, useJudge)));
        }
        auditService.record("EVALUATION_RUN", "EVALUATION", runId, AuditService.SUCCESS, "cases=" + cases.size());
        return summarize(runId, results);
    }

    /**
     * Evaluates one test case.
     *
     * @param runId    run id
     * @param testCase test case
     * @param useJudge use the LLM judge for faithfulness / relevance
     * @return persisted-ready result
     */
    EvaluationResultEntity evaluateCase(String runId, EvaluationCaseDto testCase, boolean useJudge) {
        RagService.RagResult rag = ragService.generateAnswer(testCase.question(), List.of());
        List<String> contexts = rag.context().stream().map(c -> c.chunk().getChunkText()).toList();
        String joinedContext = String.join("\n---\n", contexts);

        double faithfulness = EvaluationMetrics.heuristicFaithfulness(rag.answer(), contexts);
        double relevance = EvaluationMetrics.heuristicRelevance(rag.answer(), testCase.expectedAnswer());
        String judge = "heuristic";
        if (useJudge && !contexts.isEmpty()) {
            var judgedFaithfulness = llmJudge.faithfulness(testCase.question(), rag.answer(), joinedContext);
            var judgedRelevance = llmJudge.relevance(testCase.question(), rag.answer(), testCase.expectedAnswer());
            if (judgedFaithfulness.isPresent() && judgedRelevance.isPresent()) {
                faithfulness = judgedFaithfulness.getAsDouble();
                relevance = judgedRelevance.getAsDouble();
                judge = "llm";
            }
        }

        return EvaluationResultEntity.builder()
                .runId(runId)
                .testQuestion(testCase.question())
                .expectedAnswer(testCase.expectedAnswer())
                .generatedAnswer(rag.answer())
                .faithfulnessScore(EvaluationMetrics.round(faithfulness))
                .relevanceScore(EvaluationMetrics.round(relevance))
                .contextPrecision(EvaluationMetrics.round(
                        EvaluationMetrics.contextPrecision(testCase.expectedAnswer(), contexts)))
                .contextRecall(EvaluationMetrics.round(
                        EvaluationMetrics.contextRecall(testCase.expectedAnswer(), contexts)))
                .retrievedSources(rag.context().stream().map(ScoredChunk::chunk)
                        .map(c -> c.getSourceDocument() + " p." + c.getPageNumber()).distinct().toList())
                .latencyMs(rag.latencyMs())
                .judge(judge)
                .timestamp(Instant.now())
                .build();
    }

    /**
     * @param runId optional run filter
     * @param limit max results when no run id is given
     * @return results
     */
    public List<EvaluationResultDto> getResults(String runId, int limit) {
        List<EvaluationResultEntity> entities = runId == null || runId.isBlank()
                ? resultRepository.findAllByOrderByTimestampDesc(PageRequest.of(0, limit))
                : resultRepository.findByRunIdOrderByTimestampAsc(runId);
        return entities.stream().map(evaluationMapper::toDto).toList();
    }

    /**
     * Aggregated per-run metrics (most recent first) for trend charts.
     *
     * @param limit max runs
     * @return run summaries without per-case details
     */
    public List<EvaluationSummaryDto> listRuns(int limit) {
        List<Document> pipeline = List.of(
                new Document("$group", new Document("_id", "$runId")
                        .append("total", new Document("$sum", 1))
                        .append("faithfulness", new Document("$avg", "$faithfulnessScore"))
                        .append("relevance", new Document("$avg", "$relevanceScore"))
                        .append("precision", new Document("$avg", "$contextPrecision"))
                        .append("recall", new Document("$avg", "$contextRecall"))
                        .append("latency", new Document("$avg", "$latencyMs"))
                        .append("completedAt", new Document("$max", "$timestamp"))),
                new Document("$sort", new Document("completedAt", -1)),
                new Document("$limit", limit));
        List<EvaluationSummaryDto> runs = new ArrayList<>();
        mongoTemplate.getCollection("evaluation_results").aggregate(pipeline).forEach(d -> {
            double f = num(d, "faithfulness");
            double r = num(d, "relevance");
            double p = num(d, "precision");
            double rc = num(d, "recall");
            Date completed = d.getDate("completedAt");
            runs.add(new EvaluationSummaryDto(d.getString("_id"), ((Number) d.get("total")).intValue(),
                    EvaluationMetrics.round(f), EvaluationMetrics.round(r), EvaluationMetrics.round(p),
                    EvaluationMetrics.round(rc), EvaluationMetrics.round((f + r + p + rc) / 4),
                    (long) num(d, "latency"), completed == null ? null : completed.toInstant(), List.of()));
        });
        return runs;
    }

    /**
     * @return default dataset
     */
    public List<EvaluationCaseDto> getDataset() {
        return datasetLoader.load();
    }

    EvaluationSummaryDto summarize(String runId, List<EvaluationResultEntity> results) {
        double f = EvaluationMetrics.mean(results.stream().map(EvaluationResultEntity::getFaithfulnessScore).toList());
        double r = EvaluationMetrics.mean(results.stream().map(EvaluationResultEntity::getRelevanceScore).toList());
        double p = EvaluationMetrics.mean(results.stream().map(EvaluationResultEntity::getContextPrecision).toList());
        double rc = EvaluationMetrics.mean(results.stream().map(EvaluationResultEntity::getContextRecall).toList());
        long latency = (long) results.stream().mapToLong(EvaluationResultEntity::getLatencyMs).average().orElse(0);
        return new EvaluationSummaryDto(runId, results.size(), f, r, p, rc,
                EvaluationMetrics.round((f + r + p + rc) / 4), latency, Instant.now(),
                results.stream().map(evaluationMapper::toDto).toList());
    }

    private static double num(Document d, String key) {
        return d.get(key) instanceof Number n ? n.doubleValue() : 0d;
    }
}
