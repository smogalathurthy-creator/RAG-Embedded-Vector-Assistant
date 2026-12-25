package com.portfolio.rag.repository;

import com.portfolio.rag.model.EvaluationResultEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/** Persistence for {@link EvaluationResultEntity}. */
public interface EvaluationResultRepository extends MongoRepository<EvaluationResultEntity, String> {

    /**
     * @param runId evaluation run identifier
     * @return results of the run
     */
    List<EvaluationResultEntity> findByRunIdOrderByTimestampAsc(String runId);

    /**
     * @param pageable page
     * @return latest results across runs
     */
    List<EvaluationResultEntity> findAllByOrderByTimestampDesc(Pageable pageable);
}
