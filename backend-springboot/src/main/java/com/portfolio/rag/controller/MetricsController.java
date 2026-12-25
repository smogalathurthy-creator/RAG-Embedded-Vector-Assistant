package com.portfolio.rag.controller;

import com.portfolio.rag.dto.MetricsResponse;
import com.portfolio.rag.dto.UsageTrendPoint;
import com.portfolio.rag.service.MetricsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Monitoring dashboard endpoints.
 */
@Validated
@RestController
@RequestMapping("/api/metrics")
@RequiredArgsConstructor
@Tag(name = "Metrics", description = "Usage, latency and token consumption")
public class MetricsController {

    private final MetricsService metricsService;

    /**
     * @param days trend window
     * @return dashboard metrics
     */
    @GetMapping
    @Operation(summary = "Dashboard metrics")
    public MetricsResponse metrics(@RequestParam(defaultValue = "14") @Min(1) @Max(90) int days) {
        return metricsService.getMetrics(days);
    }

    /**
     * @param days trend window
     * @return daily usage trend
     */
    @GetMapping("/trends")
    @Operation(summary = "Daily usage trends")
    public List<UsageTrendPoint> trends(@RequestParam(defaultValue = "14") @Min(1) @Max(90) int days) {
        return metricsService.getTrends(days);
    }
}
