package com.portfolio.rag.service;

import com.portfolio.rag.model.UsageEventEntity;
import com.portfolio.rag.model.UsageEventType;
import com.portfolio.rag.repository.UsageEventRepository;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

/**
 * Records every chat (GitHub Copilot) and embedding call (tokens, latency) to MongoDB and Micrometer (exported to Prometheus /
 * Application Insights).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UsageTrackingService {

    private final UsageEventRepository usageEventRepository;
    private final MeterRegistry meterRegistry;

    /**
     * @param type         call category
     * @param model        model name
     * @param inputTokens  prompt tokens
     * @param outputTokens completion tokens
     * @param latencyMs    call latency
     * @param itemCount    number of items processed
     */
    public void record(UsageEventType type, String model, int inputTokens, int outputTokens, long latencyMs,
                       int itemCount) {
        String typeTag = type.name().toLowerCase();
        meterRegistry.counter("rag.ai.requests", "type", typeTag, "model", model).increment();
        meterRegistry.counter("rag.ai.tokens", "type", typeTag, "direction", "input").increment(inputTokens);
        meterRegistry.counter("rag.ai.tokens", "type", typeTag, "direction", "output").increment(outputTokens);
        meterRegistry.timer("rag.ai.latency", "type", typeTag).record(latencyMs, TimeUnit.MILLISECONDS);
        try {
            usageEventRepository.save(UsageEventEntity.builder()
                    .type(type).model(model)
                    .inputTokens(inputTokens).outputTokens(outputTokens).totalTokens(inputTokens + outputTokens)
                    .latencyMs(latencyMs).itemCount(itemCount)
                    .timestamp(Instant.now())
                    .build());
        } catch (RuntimeException ex) {
            log.warn("Failed to persist usage event type={}", type, ex);
        }
    }
}
