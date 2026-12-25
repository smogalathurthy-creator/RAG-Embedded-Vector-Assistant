package com.portfolio.rag.mapper;

import com.portfolio.rag.dto.EvaluationResultDto;
import com.portfolio.rag.model.EvaluationResultEntity;
import org.springframework.stereotype.Component;

/** Maps evaluation entities to DTOs. */
@Component
public class EvaluationMapper {

    /**
     * @param e evaluation result
     * @return API representation
     */
    public EvaluationResultDto toDto(EvaluationResultEntity e) {
        return new EvaluationResultDto(e.getId(), e.getRunId(), e.getTestQuestion(), e.getExpectedAnswer(),
                e.getGeneratedAnswer(), e.getFaithfulnessScore(), e.getRelevanceScore(), e.getContextPrecision(),
                e.getContextRecall(), e.getRetrievedSources(), e.getLatencyMs(), e.getJudge(), e.getTimestamp());
    }
}
