package com.portfolio.rag.evaluation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.rag.config.RagProperties;
import com.portfolio.rag.dto.EvaluationCaseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

/** Loads the evaluation dataset configured by {@code rag.evaluation.dataset}. */
@Component
@RequiredArgsConstructor
public class EvaluationDatasetLoader {

    private final ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;
    private final RagProperties ragProperties;

    /**
     * @return evaluation test cases
     */
    public List<EvaluationCaseDto> load() {
        Resource resource = resourceLoader.getResource(ragProperties.evaluation().dataset());
        try (InputStream in = resource.getInputStream()) {
            return objectMapper.readValue(in, new TypeReference<>() { });
        } catch (IOException ex) {
            throw new UncheckedIOException("Unable to load evaluation dataset " + resource.getDescription(), ex);
        }
    }
}
