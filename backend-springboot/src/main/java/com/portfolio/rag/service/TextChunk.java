package com.portfolio.rag.service;

/**
 * A chunk produced by the chunking strategy.
 *
 * @param index      position within the document
 * @param pageNumber page the chunk originates from
 * @param text       chunk text
 */
public record TextChunk(int index, int pageNumber, String text) {
}
