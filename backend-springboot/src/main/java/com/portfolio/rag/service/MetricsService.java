package com.portfolio.rag.service;

import com.portfolio.rag.dto.MetricsResponse;
import com.portfolio.rag.dto.TokenUsageDto;
import com.portfolio.rag.dto.UsageTrendPoint;
import com.portfolio.rag.model.ChatHistoryEntity;
import com.portfolio.rag.model.UsageEventEntity;
import com.portfolio.rag.model.UsageEventType;
import com.portfolio.rag.repository.ChatHistoryRepository;
import com.portfolio.rag.repository.DocumentChunkRepository;
import com.portfolio.rag.repository.DocumentRepository;
import com.portfolio.rag.repository.EvaluationResultRepository;
import com.portfolio.rag.repository.UsageEventRepository;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Aggregates dashboard / monitoring metrics from MongoDB.
 */
@Service
@RequiredArgsConstructor
public class MetricsService {

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final ChatHistoryRepository chatHistoryRepository;
    private final UsageEventRepository usageEventRepository;
    private final EvaluationResultRepository evaluationResultRepository;
    private final MongoTemplate mongoTemplate;
    private final Clock clock;

    /**
     * @param days trend window in days (1..90)
     * @return dashboard metrics
     */
    public MetricsResponse getMetrics(int days) {
        Document tokens = aggregateTokens();
        return new MetricsResponse(
                chatHistoryRepository.count(),
                documentRepository.count(),
                chunkRepository.count(),
                averageResponseTime(),
                new TokenUsageDto(longValue(tokens, "input"), longValue(tokens, "output"), longValue(tokens, "total")),
                usageEventRepository.countByType(UsageEventType.EMBEDDING),
                usageEventRepository.countByType(UsageEventType.CHAT_COMPLETION),
                evaluationResultRepository.count(),
                getTrends(days));
    }

    /**
     * Builds a gap-free daily series (UTC) for the last {@code days} days.
     *
     * @param days window size
     * @return one point per day, oldest first
     */
    public List<UsageTrendPoint> getTrends(int days) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        LocalDate first = today.minusDays(days - 1L);
        Instant from = first.atStartOfDay(ZoneOffset.UTC).toInstant();

        Map<LocalDate, List<ChatHistoryEntity>> chats = chatHistoryRepository.findByTimestampAfter(from).stream()
                .collect(Collectors.groupingBy(c -> LocalDate.ofInstant(c.getTimestamp(), ZoneOffset.UTC)));
        Map<LocalDate, List<UsageEventEntity>> events = usageEventRepository.findByTimestampAfter(from).stream()
                .collect(Collectors.groupingBy(e -> LocalDate.ofInstant(e.getTimestamp(), ZoneOffset.UTC)));

        Map<LocalDate, UsageTrendPoint> series = new TreeMap<>();
        for (LocalDate day = first; !day.isAfter(today); day = day.plusDays(1)) {
            List<ChatHistoryEntity> dayChats = chats.getOrDefault(day, List.of());
            List<UsageEventEntity> dayEvents = events.getOrDefault(day, List.of());
            long embeddingRequests = dayEvents.stream().filter(e -> e.getType() == UsageEventType.EMBEDDING).count();
            long embeddingTokens = dayEvents.stream().filter(e -> e.getType() == UsageEventType.EMBEDDING)
                    .mapToLong(UsageEventEntity::getTotalTokens).sum();
            long chatTokens = dayEvents.stream().filter(e -> e.getType() != UsageEventType.EMBEDDING)
                    .mapToLong(UsageEventEntity::getTotalTokens).sum();
            double avgLatency = dayChats.stream().mapToLong(ChatHistoryEntity::getResponseTimeMs).average().orElse(0);
            series.put(day, new UsageTrendPoint(day.toString(), dayChats.size(), embeddingRequests, chatTokens,
                    embeddingTokens, Math.round(avgLatency * 10d) / 10d));
        }
        return new ArrayList<>(series.values());
    }

    private double averageResponseTime() {
        List<Document> pipeline = List.of(new Document("$group",
                new Document("_id", null).append("avg", new Document("$avg", "$responseTimeMs"))));
        Document result = mongoTemplate.getCollection("chat_history").aggregate(pipeline).first();
        if (result == null || !(result.get("avg") instanceof Number avg)) {
            return 0d;
        }
        return Math.round(avg.doubleValue() * 10d) / 10d;
    }

    private Document aggregateTokens() {
        List<Document> pipeline = List.of(new Document("$group", new Document("_id", null)
                .append("input", new Document("$sum", "$inputTokens"))
                .append("output", new Document("$sum", "$outputTokens"))
                .append("total", new Document("$sum", "$totalTokens"))));
        Document result = mongoTemplate.getCollection("usage_events").aggregate(pipeline).first();
        return result == null ? new Document() : result;
    }

    private static long longValue(Document doc, String key) {
        Object value = doc.get(key);
        return value instanceof Number n ? n.longValue() : 0L;
    }
}
