package com.portfolio.rag.mapper;

import com.portfolio.rag.dto.CitationDto;
import com.portfolio.rag.dto.RetrievedChunkDto;
import com.portfolio.rag.model.Citation;
import com.portfolio.rag.vector.ScoredChunk;
import org.springframework.stereotype.Component;

/** Maps retrieval results to DTOs and citations. */
@Component
public class ChunkMapper {

    private static final int SNIPPET_LENGTH = 240;

    /**
     * @param chunk scored chunk
     * @return API representation
     */
    public RetrievedChunkDto toDto(ScoredChunk chunk) {
        return new RetrievedChunkDto(chunk.chunk().getId(), chunk.chunk().getDocumentId(),
                chunk.chunk().getSourceDocument(), chunk.chunk().getPageNumber(), chunk.chunk().getChunkText(),
                round(chunk.vectorScore()), round(chunk.keywordScore()), round(chunk.score()));
    }

    /**
     * @param chunk scored chunk
     * @return citation pointing at the chunk's document and page
     */
    public CitationDto toCitation(ScoredChunk chunk) {
        return new CitationDto(chunk.chunk().getSourceDocument(), chunk.chunk().getPageNumber(),
                chunk.chunk().getDocumentId(), chunk.chunk().getId(), snippet(chunk.chunk().getChunkText()),
                round(chunk.score()));
    }

    /**
     * @param dto citation DTO
     * @return persisted citation
     */
    public Citation toModel(CitationDto dto) {
        return Citation.builder().document(dto.document()).page(dto.page()).documentId(dto.documentId())
                .chunkId(dto.chunkId()).snippet(dto.snippet()).score(dto.score()).build();
    }

    /**
     * @param model persisted citation
     * @return citation DTO
     */
    public CitationDto toDto(Citation model) {
        return new CitationDto(model.getDocument(), model.getPage(), model.getDocumentId(), model.getChunkId(),
                model.getSnippet(), model.getScore());
    }

    static String snippet(String text) {
        if (text == null) {
            return "";
        }
        String flat = text.replaceAll("\\s+", " ").trim();
        return flat.length() <= SNIPPET_LENGTH ? flat : flat.substring(0, SNIPPET_LENGTH) + "...";
    }

    static double round(double value) {
        return Math.round(value * 10_000d) / 10_000d;
    }
}
