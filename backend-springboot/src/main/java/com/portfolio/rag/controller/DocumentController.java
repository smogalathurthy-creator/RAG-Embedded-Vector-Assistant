package com.portfolio.rag.controller;

import com.portfolio.rag.dto.DocumentResponse;
import com.portfolio.rag.service.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Document management endpoints.
 */
@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
@Tag(name = "Documents", description = "Upload, list and delete knowledge documents")
public class DocumentController {

    private final DocumentService documentService;

    /**
     * @param file PDF, DOCX or TXT file
     * @return ingested document
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload and ingest a document (extract, chunk, embed, store)")
    public ResponseEntity<DocumentResponse> upload(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(documentService.upload(file));
    }

    /**
     * @return all documents
     */
    @GetMapping
    @Operation(summary = "List documents")
    public List<DocumentResponse> list() {
        return documentService.listDocuments();
    }

    /**
     * @param id document id
     * @return document
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get a document")
    public DocumentResponse get(@PathVariable String id) {
        return documentService.getDocument(id);
    }

    /**
     * @param id document id
     * @return 204
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a document and its vectors")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        documentService.deleteDocument(id);
        return ResponseEntity.noContent().build();
    }
}
