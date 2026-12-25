package com.portfolio.rag.exception;

/** Thrown when the LLM / embedding provider is unavailable or not configured (HTTP 503). */
public class AiServiceException extends RuntimeException {
    /**
     * @param message safe, user facing message
     * @param cause   root cause
     */
    public AiServiceException(String message, Throwable cause) {
        super(message, cause);
    }

    /** @param message safe, user facing message */
    public AiServiceException(String message) {
        super(message);
    }
}
