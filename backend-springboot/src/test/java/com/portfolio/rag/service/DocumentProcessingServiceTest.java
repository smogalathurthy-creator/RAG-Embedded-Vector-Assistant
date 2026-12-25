package com.portfolio.rag.service;

import com.portfolio.rag.TestFixtures;
import com.portfolio.rag.exception.DocumentProcessingException;
import com.portfolio.rag.model.DocumentChunkEntity;
import com.portfolio.rag.model.DocumentEntity;
import com.portfolio.rag.repository.DocumentChunkRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentProcessingServiceTest {

    private final TextExtractionService extraction = mock(TextExtractionService.class);
    private final EmbeddingService embedding = mock(EmbeddingService.class);
    private final DocumentChunkRepository chunks = mock(DocumentChunkRepository.class);
    private final DocumentProcessingService service =
            new DocumentProcessingService(extraction, embedding, chunks, TestFixtures.ragProperties());

    private final DocumentEntity document = DocumentEntity.builder()
            .id("d1").documentName("HRPolicy.pdf").filePath("/tmp/hr.pdf").build();

    @Test
    @SuppressWarnings("unchecked")
    void processesPagesIntoEmbeddedChunks() {
        when(extraction.extract(any(Path.class), any())).thenReturn(List.of(
                new PageText(1, "  PTO   policy text "), new PageText(2, "   "), new PageText(3, "Sick leave")));
        when(embedding.batchCreateEmbeddings(anyList())).thenReturn(List.of(List.of(0.1), List.of(0.2)));
        when(chunks.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        DocumentProcessingService.ProcessingResult result = service.process(document, "pdf");

        assertThat(result.pageCount()).isEqualTo(2);
        assertThat(result.chunkCount()).isEqualTo(2);
        ArgumentCaptor<List<DocumentChunkEntity>> captor = ArgumentCaptor.forClass(List.class);
        verify(chunks).saveAll(captor.capture());
        assertThat(captor.getValue()).extracting(DocumentChunkEntity::getPageNumber).containsExactly(1, 3);
        assertThat(captor.getValue().getFirst().getChunkText()).isEqualTo("PTO policy text");
        assertThat(captor.getValue().getFirst().getSourceDocument()).isEqualTo("HRPolicy.pdf");
    }

    @Test
    void failsAndCompensatesWhenNoText() {
        when(extraction.extract(any(Path.class), any())).thenReturn(List.of(new PageText(1, " ")));
        assertThatThrownBy(() -> service.process(document, "pdf")).isInstanceOf(DocumentProcessingException.class);
        verify(chunks).deleteByDocumentId("d1");
    }

    @Test
    void rejectsMismatchedEmbeddingCount() {
        when(embedding.batchCreateEmbeddings(anyList())).thenReturn(List.of());
        assertThatThrownBy(() -> service.generateEmbeddings(List.of(new TextChunk(0, 1, "x"))))
                .isInstanceOf(DocumentProcessingException.class);
    }
}
