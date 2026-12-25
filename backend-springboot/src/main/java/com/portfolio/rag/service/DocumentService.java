package com.portfolio.rag.service;

import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.dto.DocumentResponse;
import com.portfolio.rag.exception.DocumentProcessingException;
import com.portfolio.rag.exception.DuplicateDocumentException;
import com.portfolio.rag.exception.InvalidFileException;
import com.portfolio.rag.exception.ResourceNotFoundException;
import com.portfolio.rag.mapper.DocumentMapper;
import com.portfolio.rag.model.DocumentEntity;
import com.portfolio.rag.model.DocumentStatus;
import com.portfolio.rag.repository.DocumentChunkRepository;
import com.portfolio.rag.repository.DocumentRepository;
import com.portfolio.rag.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * Orchestrates document upload, listing and deletion.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentService {

    private static final int MAX_NAME_LENGTH = 200;

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final DocumentProcessingService processingService;
    private final FileStorageService fileStorageService;
    private final DocumentMapper documentMapper;
    private final AuditService auditService;
    private final RagProperties ragProperties;

    /**
     * Validates, stores and ingests an uploaded file.
     *
     * @param file uploaded multipart file
     * @return ingested document
     */
    public DocumentResponse upload(MultipartFile file) {
        String name = sanitizeFileName(file.getOriginalFilename());
        String extension = validate(file, name);

        FileStorageService.StoredFile stored = fileStorageService.store(file, extension);
        documentRepository.findByChecksum(stored.checksum()).ifPresent(existing -> {
            fileStorageService.delete(stored.path().toString());
            auditService.record("DOCUMENT_UPLOAD", "DOCUMENT", existing.getId(), AuditService.FAILURE, "duplicate");
            throw new DuplicateDocumentException(name, existing.getId());
        });

        DocumentEntity document = documentRepository.save(DocumentEntity.builder()
                .documentName(name)
                .filePath(stored.path().toString())
                .uploadDate(Instant.now())
                .uploadedBy(SecurityUtils.currentUsername())
                .contentType(file.getContentType())
                .sizeBytes(file.getSize())
                .checksum(stored.checksum())
                .status(DocumentStatus.PROCESSING)
                .build());

        try {
            DocumentProcessingService.ProcessingResult result = processingService.process(document, extension);
            document.setStatus(DocumentStatus.READY);
            document.setChunkCount(result.chunkCount());
            document.setPageCount(result.pageCount());
            documentRepository.save(document);
            auditService.record("DOCUMENT_UPLOAD", "DOCUMENT", document.getId(), AuditService.SUCCESS,
                    "chunks=" + result.chunkCount());
            return documentMapper.toResponse(document);
        } catch (RuntimeException ex) {
            // Remove failed upload so the same file can be retried after the cause is fixed
            fileStorageService.delete(document.getFilePath());
            documentRepository.delete(document);
            auditService.record("DOCUMENT_UPLOAD", "DOCUMENT", document.getId(), AuditService.FAILURE,
                    ex.getClass().getSimpleName());
            throw ex;
        }
    }

    /**
     * @return all documents, newest first
     */
    public List<DocumentResponse> listDocuments() {
        return documentRepository.findAllBy(Sort.by(Sort.Direction.DESC, "uploadDate")).stream()
                .map(documentMapper::toResponse)
                .toList();
    }

    /**
     * @param id document id
     * @return document
     */
    public DocumentResponse getDocument(String id) {
        return documentRepository.findById(id).map(documentMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Document", id));
    }

    /**
     * Deletes a document, its chunks/vectors and the stored file.
     *
     * @param id document id
     */
    public void deleteDocument(String id) {
        DocumentEntity document = documentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Document", id));
        long chunks = chunkRepository.deleteByDocumentId(id);
        fileStorageService.delete(document.getFilePath());
        documentRepository.delete(document);
        auditService.record("DOCUMENT_DELETE", "DOCUMENT", id, AuditService.SUCCESS, "chunks=" + chunks);
    }

    /** Validates presence, extension, and file signature ("magic bytes"). */
    String validate(MultipartFile file, String name) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("File is empty");
        }
        String extension = StringUtils.getFilenameExtension(name);
        if (extension == null || !ragProperties.storage().allowedExtensions().contains(extension.toLowerCase(Locale.ROOT))) {
            throw new InvalidFileException("Unsupported file type. Allowed: "
                    + String.join(", ", ragProperties.storage().allowedExtensions()));
        }
        extension = extension.toLowerCase(Locale.ROOT);
        byte[] header = readHeader(file);
        boolean signatureOk = switch (extension) {
            case "pdf" -> startsWith(header, new byte[]{'%', 'P', 'D', 'F'});
            case "docx" -> startsWith(header, new byte[]{'P', 'K', 3, 4});
            case "txt" -> !containsNullByte(header);
            default -> false;
        };
        if (!signatureOk) {
            throw new InvalidFileException("File content does not match its ." + extension + " extension");
        }
        return extension;
    }

    /**
     * Strips any path component and unsafe characters from a client supplied file name.
     *
     * @param original client file name
     * @return safe display name
     */
    static String sanitizeFileName(String original) {
        if (!StringUtils.hasText(original)) {
            throw new InvalidFileException("File name is required");
        }
        String name = StringUtils.getFilename(original.replace('\\', '/'));
        name = name == null ? "" : name.replaceAll("[^A-Za-z0-9._ ()-]", "_").trim();
        if (name.isEmpty() || name.startsWith(".")) {
            throw new InvalidFileException("Invalid file name");
        }
        return name.length() > MAX_NAME_LENGTH ? name.substring(name.length() - MAX_NAME_LENGTH) : name;
    }

    private static byte[] readHeader(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return in.readNBytes(512);
        } catch (IOException ex) {
            throw new DocumentProcessingException("Unable to read uploaded file", ex);
        }
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean containsNullByte(byte[] data) {
        for (byte b : data) {
            if (b == 0) {
                return true;
            }
        }
        return false;
    }
}
