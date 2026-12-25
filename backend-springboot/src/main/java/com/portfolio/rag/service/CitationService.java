package com.portfolio.rag.service;

import com.portfolio.rag.dto.CitationDto;
import com.portfolio.rag.mapper.ChunkMapper;
import com.portfolio.rag.vector.ScoredChunk;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Citation engine: maps inline markers such as {@code [2]} in the generated answer back to the retrieved chunks
 * and returns one citation per (document, page).
 */
@Service
@RequiredArgsConstructor
public class CitationService {

    private static final Pattern MARKER = Pattern.compile("\\[(\\d{1,2})]");

    private final ChunkMapper chunkMapper;

    /**
     * @param answer  generated answer
     * @param context chunks supplied to the LLM, in prompt order
     * @return de-duplicated citations, in order of first reference
     */
    public List<CitationDto> extractCitations(String answer, List<ScoredChunk> context) {
        if (answer == null || context.isEmpty() || answer.contains(PromptBuilder.NO_ANSWER)) {
            return List.of();
        }
        Set<Integer> referenced = new LinkedHashSet<>();
        Matcher matcher = MARKER.matcher(answer);
        while (matcher.find()) {
            int index = Integer.parseInt(matcher.group(1)) - 1;
            if (index >= 0 && index < context.size()) {
                referenced.add(index);
            }
        }
        List<ScoredChunk> cited = new ArrayList<>();
        if (referenced.isEmpty()) {
            cited.addAll(context);
        } else {
            referenced.forEach(i -> cited.add(context.get(i)));
        }
        Map<String, CitationDto> unique = new LinkedHashMap<>();
        for (ScoredChunk chunk : cited) {
            CitationDto citation = chunkMapper.toCitation(chunk);
            String key = citation.documentId() + "#" + citation.page();
            unique.merge(key, citation, (a, b) -> a.score() >= b.score() ? a : b);
        }
        return List.copyOf(unique.values());
    }
}
