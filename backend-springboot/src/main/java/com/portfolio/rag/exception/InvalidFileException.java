package com.portfolio.rag.exception;

/** Thrown when an uploaded file fails validation (HTTP 400). */
public class InvalidFileException extends RuntimeException {
    /** @param message safe, user facing message */
    public InvalidFileException(String message) {
        super(message);
    }
}
