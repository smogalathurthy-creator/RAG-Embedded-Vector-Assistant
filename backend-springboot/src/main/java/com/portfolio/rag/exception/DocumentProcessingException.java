package com.portfolio.rag.exception;

/** Thrown when text extraction, chunking or embedding of a document fails (HTTP 422). */
public class DocumentProcessingException extends RuntimeException {
    /**
     * @param message safe, user facing message
     * @param cause   root cause (logged, never returned to clients)
     */
    public DocumentProcessingException(String message, Throwable cause) {
        super(message, cause);
    }

    /** @param message safe, user facing message */
    public DocumentProcessingException(String message) {
        super(message);
    }
}
