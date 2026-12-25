package com.portfolio.rag.service;

/**
 * Text extracted from a single page (PDF page, DOCX page-break section or TXT form-feed section).
 *
 * @param pageNumber 1-based page number
 * @param text       page text
 */
public record PageText(int pageNumber, String text) {
}
