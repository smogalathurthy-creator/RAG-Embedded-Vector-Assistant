package com.portfolio.rag.evaluation;

import com.portfolio.rag.service.PromptBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class EvaluationMetricsTest {

    private static final String EXPECTED = "Full-time employees receive 15 PTO days annually.";

    @Test
    void contextRecallMeasuresCoverageOfExpectedFacts() {
        assertThat(EvaluationMetrics.contextRecall(EXPECTED,
                List.of("Full-time employees receive 15 PTO days annually during the first five years.")))
                .isEqualTo(1d);
        assertThat(EvaluationMetrics.contextRecall(EXPECTED, List.of("Passwords must be long."))).isZero();
    }

    @Test
    void contextPrecisionRewardsRelevantChunksRankedFirst() {
        String relevant = "Employees receive 15 PTO days annually.";
        String irrelevant = "Passwords must be 14 characters.";
        double good = EvaluationMetrics.contextPrecision(EXPECTED, List.of(relevant, irrelevant));
        double bad = EvaluationMetrics.contextPrecision(EXPECTED, List.of(irrelevant, relevant));
        assertThat(good).isEqualTo(1d);
        assertThat(bad).isCloseTo(0.5, within(1e-9));
        assertThat(EvaluationMetrics.contextPrecision(EXPECTED, List.of())).isZero();
    }

    @Test
    void negativeCasesRewardRefusal() {
        assertThat(EvaluationMetrics.heuristicRelevance(PromptBuilder.NO_ANSWER, PromptBuilder.NO_ANSWER)).isEqualTo(1d);
        assertThat(EvaluationMetrics.heuristicRelevance("Options vest over 4 years.", PromptBuilder.NO_ANSWER)).isZero();
        assertThat(EvaluationMetrics.contextPrecision(PromptBuilder.NO_ANSWER, List.of())).isEqualTo(1d);
        assertThat(EvaluationMetrics.contextRecall(PromptBuilder.NO_ANSWER, List.of("x"))).isEqualTo(1d);
    }

    @Test
    void faithfulnessDetectsUnsupportedClaims() {
        List<String> context = List.of("Employees receive 15 PTO days annually.");
        assertThat(EvaluationMetrics.heuristicFaithfulness("Employees receive 15 PTO days [1].", context)).isEqualTo(1d);
        assertThat(EvaluationMetrics.heuristicFaithfulness("Contractors get unlimited vacation bonuses.", context))
                .isLessThan(0.3);
        assertThat(EvaluationMetrics.heuristicFaithfulness(PromptBuilder.NO_ANSWER, context)).isEqualTo(1d);
    }

    @Test
    void relevanceIsTokenF1() {
        assertThat(EvaluationMetrics.heuristicRelevance(EXPECTED, EXPECTED)).isEqualTo(1d);
        assertThat(EvaluationMetrics.heuristicRelevance(PromptBuilder.NO_ANSWER, EXPECTED)).isZero();
    }

    @Test
    void meanAndRoundClamp() {
        assertThat(EvaluationMetrics.mean(List.of(0.5, 1.0))).isEqualTo(0.75);
        assertThat(EvaluationMetrics.mean(List.of())).isZero();
        assertThat(EvaluationMetrics.round(1.7)).isEqualTo(1d);
        assertThat(EvaluationMetrics.round(-1)).isZero();
    }
}
