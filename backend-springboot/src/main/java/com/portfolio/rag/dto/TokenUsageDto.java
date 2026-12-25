package com.portfolio.rag.dto;

/** Token consumption (single request or aggregated). */
public record TokenUsageDto(long inputTokens, long outputTokens, long totalTokens) {

    /** @return zero usage */
    public static TokenUsageDto empty() {
        return new TokenUsageDto(0, 0, 0);
    }

    /**
     * @param other usage to add
     * @return summed usage
     */
    public TokenUsageDto plus(TokenUsageDto other) {
        return new TokenUsageDto(inputTokens + other.inputTokens, outputTokens + other.outputTokens,
                totalTokens + other.totalTokens);
    }
}
