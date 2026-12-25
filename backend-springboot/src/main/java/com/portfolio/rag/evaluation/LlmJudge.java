package com.portfolio.rag.evaluation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.rag.model.UsageEventType;
import com.portfolio.rag.service.LlmService;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.OptionalDouble;

/**
 * LLM-as-judge scorer for faithfulness and answer relevance (GitHub Copilot chat model).
 * Any failure returns an empty result so the caller can fall back to heuristic metrics.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LlmJudge {

    static final String FAITHFULNESS_PROMPT = """
            You are a strict evaluator of retrieval augmented generation systems.
            Score FAITHFULNESS: the fraction of factual claims in the ANSWER that are directly supported by the CONTEXT.
            1.0 = every claim is supported, 0.0 = no claim is supported. A refusal stating the answer cannot be found
            scores 1.0. Respond ONLY with JSON: {"score": <number between 0 and 1>, "reason": "<one sentence>"}
            """;

    static final String RELEVANCE_PROMPT = """
            You are a strict evaluator of question answering systems.
            Score ANSWER RELEVANCE: how correctly and completely the ANSWER addresses the QUESTION compared with the
            EXPECTED ANSWER. 1.0 = equivalent meaning, 0.0 = wrong or unrelated.
            Respond ONLY with JSON: {"score": <number between 0 and 1>, "reason": "<one sentence>"}
            """;

    private final LlmService llmService;
    private final ObjectMapper objectMapper;

    /**
     * @param question question
     * @param answer   generated answer
     * @param context  retrieved context
     * @return score or empty on failure
     */
    public OptionalDouble faithfulness(String question, String answer, String context) {
        return judge(FAITHFULNESS_PROMPT,
                "QUESTION:\n" + question + "\n\nCONTEXT:\n" + context + "\n\nANSWER:\n" + answer);
    }

    /**
     * @param question       question
     * @param answer         generated answer
     * @param expectedAnswer ground truth
     * @return score or empty on failure
     */
    public OptionalDouble relevance(String question, String answer, String expectedAnswer) {
        return judge(RELEVANCE_PROMPT,
                "QUESTION:\n" + question + "\n\nEXPECTED ANSWER:\n" + expectedAnswer + "\n\nANSWER:\n" + answer);
    }

    private OptionalDouble judge(String system, String user) {
        try {
            String raw = llmService.chat(List.of(SystemMessage.from(system), UserMessage.from(user)),
                    UsageEventType.EVALUATION_JUDGE).text();
            return parseScore(raw);
        } catch (RuntimeException ex) {
            log.warn("LLM judge failed, falling back to heuristic metric: {}", ex.getMessage());
            return OptionalDouble.empty();
        }
    }

    /**
     * Extracts {@code score} from a JSON object embedded in the model output.
     *
     * @param raw model output
     * @return score in [0, 1] or empty
     */
    OptionalDouble parseScore(String raw) {
        if (raw == null) {
            return OptionalDouble.empty();
        }
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return OptionalDouble.empty();
        }
        try {
            JsonNode node = objectMapper.readTree(raw.substring(start, end + 1));
            JsonNode score = node.get("score");
            if (score == null || !score.isNumber()) {
                return OptionalDouble.empty();
            }
            return OptionalDouble.of(EvaluationMetrics.round(score.asDouble()));
        } catch (Exception ex) {
            return OptionalDouble.empty();
        }
    }
}
