package com.portfolio.rag.service;

import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.exception.DocumentProcessingException;
import com.portfolio.rag.model.DocumentChunkEntity;
import com.portfolio.rag.model.DocumentEntity;
import com.portfolio.rag.repository.DocumentChunkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Document ingestion pipeline: extract -&gt; clean -&gt; chunk -&gt; embed -&gt; store.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentProcessingService {

    private final TextExtractionService textExtractionService;
    private final EmbeddingService embeddingService;
    private final DocumentChunkRepository chunkRepository;
    private final RagProperties ragProperties;

    /**
     * Outcome of processing a document.
     *
     * @param pageCount  number of pages extracted
     * @param chunkCount number of chunks stored
     */
    public record ProcessingResult(int pageCount, int chunkCount) { }

    /**
     * Runs the full pipeline for a stored document. On failure all partially written chunks are removed
     * (compensating action) so the vector store never contains orphaned data.
     *
     * @param document  persisted document metadata
     * @param extension validated file extension
     * @return processing result
     */
    public ProcessingResult process(DocumentEntity document, String extension) {
        long began = System.currentTimeMillis();
        try {
            List<PageText> pages = extractText(Path.of(document.getFilePath()), extension);
            List<TextChunk> chunks = chunkDocument(pages);
            if (chunks.isEmpty()) {
                throw new DocumentProcessingException("No extractable text found in document");
            }
            List<List<Double>> embeddings = generateEmbeddings(chunks);
            int saved = saveChunks(document, chunks, embeddings);
            log.info("Ingested document id={} pages={} chunks={} in {} ms", document.getId(), pages.size(), saved,
                    System.currentTimeMillis() - began);
            return new ProcessingResult(pages.size(), saved);
        } catch (RuntimeException ex) {
            chunkRepository.deleteByDocumentId(document.getId());
            throw ex;
        }
    }

    /**
     * Extracts and cleans text per page.
     *
     * @param file      stored file
     * @param extension pdf, docx or txt
     * @return cleaned non-empty pages
     */
    public List<PageText> extractText(Path file, String extension) {
        return textExtractionService.extract(file, extension).stream()
                .map(p -> new PageText(p.pageNumber(), TextCleaner.clean(p.text())))
                .filter(p -> !p.text().isBlank())
                .toList();
    }

    /**
     * Splits pages into overlapping chunks (size / overlap from {@code rag.chunking}). Chunks never span pages so
     * citations can reference an exact page.
     *
     * @param pages cleaned pages
     * @return ordered chunks
     */
    public List<TextChunk> chunkDocument(List<PageText> pages) {
        int size = ragProperties.chunking().chunkSize();
        int overlap = ragProperties.chunking().chunkOverlap();
        List<TextChunk> chunks = new ArrayList<>();
        for (PageText page : pages) {
            for (String text : TextChunker.chunk(page.text(), size, overlap)) {
                chunks.add(new TextChunk(chunks.size(), page.pageNumber(), text));
            }
        }
        return chunks;
    }

    /**
     * @param chunks chunks to embed
     * @return one embedding per chunk
     */
    public List<List<Double>> generateEmbeddings(List<TextChunk> chunks) {
        List<List<Double>> embeddings = embeddingService.batchCreateEmbeddings(
                chunks.stream().map(TextChunk::text).toList());
        if (embeddings.size() != chunks.size()) {
            throw new DocumentProcessingException("Embedding count does not match chunk count");
        }
        return embeddings;
    }

    /**
     * Persists chunks with their embeddings into the Atlas vector collection.
     *
     * @param document   parent document
     * @param chunks     chunks
     * @param embeddings embeddings aligned with chunks
     * @return number of saved chunks
     */
    public int saveChunks(DocumentEntity document, List<TextChunk> chunks, List<List<Double>> embeddings) {
        Instant now = Instant.now();
        List<DocumentChunkEntity> entities = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            TextChunk chunk = chunks.get(i);
            entities.add(DocumentChunkEntity.builder()
                    .documentId(document.getId())
                    .chunkIndex(chunk.index())
                    .chunkText(chunk.text())
                    .embedding(embeddings.get(i))
                    .pageNumber(chunk.pageNumber())
                    .sourceDocument(document.getDocumentName())
                    .createdDate(now)
                    .build());
        }
        return chunkRepository.saveAll(entities).size();
    }
}
