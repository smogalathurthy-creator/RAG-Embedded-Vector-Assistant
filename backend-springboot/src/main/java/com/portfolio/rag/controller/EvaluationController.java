package com.portfolio.rag.controller;

import com.portfolio.rag.dto.EvaluationCaseDto;
import com.portfolio.rag.dto.EvaluationResultDto;
import com.portfolio.rag.dto.EvaluationRunRequest;
import com.portfolio.rag.dto.EvaluationSummaryDto;
import com.portfolio.rag.evaluation.EvaluationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * RAG evaluation endpoints.
 */
@Validated
@RestController
@RequestMapping("/api/evaluation")
@RequiredArgsConstructor
@Tag(name = "Evaluation", description = "Faithfulness, relevance, context precision and recall")
public class EvaluationController {

    private final EvaluationService evaluationService;

    /**
     * @param request optional custom cases; empty body runs the bundled dataset
     * @return run summary
     */
    @PostMapping("/run")
    @Operation(summary = "Run an evaluation (bundled dataset when no cases are supplied)")
    public EvaluationSummaryDto run(@Valid @RequestBody(required = false) EvaluationRunRequest request) {
        return evaluationService.runEvaluation(request);
    }

    /**
     * @param runId optional run filter
     * @param limit max results when no run id is supplied
     * @return evaluation results
     */
    @GetMapping("/results")
    @Operation(summary = "Get evaluation results")
    public List<EvaluationResultDto> results(@RequestParam(required = false) @Size(max = 64) String runId,
                                             @RequestParam(defaultValue = "100") @Min(1) @Max(500) int limit) {
        return evaluationService.getResults(runId, limit);
    }

    /**
     * @param limit max runs
     * @return run summaries
     */
    @GetMapping("/runs")
    @Operation(summary = "List evaluation runs with aggregated metrics")
    public List<EvaluationSummaryDto> runs(@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return evaluationService.listRuns(limit);
    }

    /**
     * @return bundled dataset
     */
    @GetMapping("/dataset")
    @Operation(summary = "View the bundled evaluation dataset")
    public List<EvaluationCaseDto> dataset() {
        return evaluationService.getDataset();
    }
}
