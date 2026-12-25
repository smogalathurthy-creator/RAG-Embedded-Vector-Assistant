package com.portfolio.rag.exception;

/** Thrown when a requested resource does not exist (HTTP 404). */
public class ResourceNotFoundException extends RuntimeException {
    /**
     * @param resource resource type
     * @param id       identifier
     */
    public ResourceNotFoundException(String resource, String id) {
        super(resource + " not found: " + id);
    }
}
