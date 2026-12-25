package com.portfolio.rag.service;

import com.portfolio.rag.TestFixtures;
import com.portfolio.rag.exception.DuplicateDocumentException;
import com.portfolio.rag.exception.InvalidFileException;
import com.portfolio.rag.exception.ResourceNotFoundException;
import com.portfolio.rag.mapper.DocumentMapper;
import com.portfolio.rag.model.DocumentEntity;
import com.portfolio.rag.model.DocumentStatus;
import com.portfolio.rag.repository.DocumentChunkRepository;
import com.portfolio.rag.repository.DocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentServiceTest {

    private DocumentRepository documentRepository;
    private DocumentChunkRepository chunkRepository;
    private DocumentProcessingService processing;
    private FileStorageService storage;
    private DocumentService service;

    @BeforeEach
    void setUp() {
        documentRepository = mock(DocumentRepository.class);
        chunkRepository = mock(DocumentChunkRepository.class);
        processing = mock(DocumentProcessingService.class);
        storage = mock(FileStorageService.class);
        service = new DocumentService(documentRepository, chunkRepository, processing, storage, new DocumentMapper(),
                mock(AuditService.class), TestFixtures.ragProperties());
        when(documentRepository.save(any())).thenAnswer(inv -> {
            DocumentEntity e = inv.getArgument(0);
            if (e.getId() == null) {
                e.setId("doc-1");
            }
            return e;
        });
    }

    @Test
    void uploadsAndIngestsTextFile() {
        MockMultipartFile file = new MockMultipartFile("file", "HRPolicy.txt", "text/plain", "PTO is 15 days".getBytes());
        when(storage.store(any(), eq("txt"))).thenReturn(new FileStorageService.StoredFile(Path.of("/tmp/x.txt"), "abc"));
        when(documentRepository.findByChecksum("abc")).thenReturn(Optional.empty());
        when(processing.process(any(), eq("txt"))).thenReturn(new DocumentProcessingService.ProcessingResult(1, 3));

        var response = service.upload(file);

        assertThat(response.status()).isEqualTo(DocumentStatus.READY);
        assertThat(response.chunkCount()).isEqualTo(3);
        assertThat(response.documentName()).isEqualTo("HRPolicy.txt");
    }

    @Test
    void rejectsDuplicateContent() {
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());
        when(storage.store(any(), anyString())).thenReturn(new FileStorageService.StoredFile(Path.of("/tmp/a.txt"), "dup"));
        when(documentRepository.findByChecksum("dup")).thenReturn(Optional.of(DocumentEntity.builder().id("old").build()));
        assertThatThrownBy(() -> service.upload(file)).isInstanceOf(DuplicateDocumentException.class);
        verify(storage).delete("/tmp/a.txt");
    }

    @Test
    void cleansUpWhenProcessingFails() {
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());
        when(storage.store(any(), anyString())).thenReturn(new FileStorageService.StoredFile(Path.of("/tmp/a.txt"), "c"));
        when(documentRepository.findByChecksum("c")).thenReturn(Optional.empty());
        when(processing.process(any(), anyString())).thenThrow(new IllegalStateException("boom"));

        assertThatThrownBy(() -> service.upload(file)).isInstanceOf(IllegalStateException.class);
        verify(documentRepository).delete(any(DocumentEntity.class));
        verify(storage).delete("/tmp/a.txt");
    }

    @Test
    void rejectsUnsupportedExtensionAndSpoofedContent() {
        assertThatThrownBy(() -> service.validate(
                new MockMultipartFile("file", "a.exe", null, "MZ".getBytes()), "a.exe"))
                .isInstanceOf(InvalidFileException.class);
        assertThatThrownBy(() -> service.validate(
                new MockMultipartFile("file", "a.pdf", null, "not a pdf".getBytes()), "a.pdf"))
                .isInstanceOf(InvalidFileException.class).hasMessageContaining("does not match");
        assertThat(service.validate(new MockMultipartFile("file", "a.pdf", null, "%PDF-1.7".getBytes()), "a.pdf"))
                .isEqualTo("pdf");
    }

    @Test
    void sanitizesPathTraversalInFileName() {
        assertThat(DocumentService.sanitizeFileName("../../etc/passwd.txt")).isEqualTo("passwd.txt");
        assertThat(DocumentService.sanitizeFileName("C:\\Users\\x\\HR Policy$.pdf")).isEqualTo("HR Policy_.pdf");
        assertThatThrownBy(() -> DocumentService.sanitizeFileName(".env")).isInstanceOf(InvalidFileException.class);
    }

    @Test
    void deleteRemovesChunksFileAndMetadata() {
        DocumentEntity doc = DocumentEntity.builder().id("d1").filePath("/tmp/d1.pdf").build();
        when(documentRepository.findById("d1")).thenReturn(Optional.of(doc));
        service.deleteDocument("d1");
        verify(chunkRepository).deleteByDocumentId("d1");
        verify(storage).delete("/tmp/d1.pdf");
        verify(documentRepository).delete(doc);
    }

    @Test
    void deleteUnknownDocumentFails() {
        when(documentRepository.findById("x")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.deleteDocument("x")).isInstanceOf(ResourceNotFoundException.class);
    }
}
