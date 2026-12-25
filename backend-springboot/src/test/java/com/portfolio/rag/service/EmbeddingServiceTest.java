package com.portfolio.rag.service;

import com.portfolio.rag.TestFixtures;
import com.portfolio.rag.config.AiConfig;
import com.portfolio.rag.exception.AiServiceException;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.model.output.TokenUsage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmbeddingServiceTest {

    private EmbeddingService service(EmbeddingModel model, UsageTrackingService usage) {
        return new EmbeddingService(model, TestFixtures.ragProperties(), usage);
    }

    @Test
    void batchesRequestsAndPreservesOrder() {
        EmbeddingModel model = mock(EmbeddingModel.class);
        UsageTrackingService usage = mock(UsageTrackingService.class);
        when(model.embedAll(anyList())).thenAnswer(inv -> {
            List<TextSegment> segments = inv.getArgument(0);
            return Response.from(segments.stream()
                    .map(s -> Embedding.from(new float[]{s.text().length(), 1f})).toList(), new TokenUsage(7));
        });

        List<List<Double>> vectors = service(model, usage).batchCreateEmbeddings(List.of("a", "bb", "ccc"));

        assertThat(vectors).extracting(v -> v.getFirst()).containsExactly(1d, 2d, 3d);
        verify(model, times(2)).embedAll(anyList()); // batch size 2
        verify(usage, times(2)).record(eq(com.portfolio.rag.model.UsageEventType.EMBEDDING),
                eq(AiConfig.EMBEDDING_MODEL_NAME), eq(7), eq(0), anyLong(), anyInt());
    }

    @Test
    void returnsEmptyForNoInput() {
        EmbeddingModel model = mock(EmbeddingModel.class);
        assertThat(service(model, mock(UsageTrackingService.class)).batchCreateEmbeddings(List.of())).isEmpty();
        verify(model, times(0)).embedAll(anyList());
    }

    @Test
    void wrapsProviderErrors() {
        EmbeddingModel model = mock(EmbeddingModel.class);
        when(model.embedAll(anyList())).thenThrow(new RuntimeException("429"));
        assertThatThrownBy(() -> service(model, mock(UsageTrackingService.class)).createEmbedding("x"))
                .isInstanceOf(AiServiceException.class);
    }
}
