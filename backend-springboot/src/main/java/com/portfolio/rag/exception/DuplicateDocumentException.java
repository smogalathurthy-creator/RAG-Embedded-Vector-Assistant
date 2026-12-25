package com.portfolio.rag.exception;

/** Thrown when identical content was already ingested (HTTP 409). */
public class DuplicateDocumentException extends RuntimeException {
    private final String existingDocumentId;

    /**
     * @param documentName       uploaded name
     * @param existingDocumentId id of the existing document
     */
    public DuplicateDocumentException(String documentName, String existingDocumentId) {
        super("Document '" + documentName + "' has already been uploaded");
        this.existingDocumentId = existingDocumentId;
    }

    /** @return id of the previously ingested document */
    public String getExistingDocumentId() {
        return existingDocumentId;
    }
}
