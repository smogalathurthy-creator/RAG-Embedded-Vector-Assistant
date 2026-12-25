# ADR-0001: MongoDB Atlas as the single operational + vector store

**Status:** Accepted

## Context
RAG needs (a) document metadata, (b) chunks with embeddings and ANN search, (c) full-text search, and (d) chat/evaluation history.
Options: a dedicated vector DB (Pinecone, Qdrant) plus an operational DB, PostgreSQL + pgvector, or MongoDB Atlas.

## Decision
Use MongoDB Atlas with **Atlas Vector Search** (HNSW, cosine) and **Atlas Search** (Lucene BM25) on the same `document_chunks` collection.

## Consequences
- One datastore, one backup/security model, and no dual-write consistency issues between metadata and vectors.
- Hybrid retrieval queries the same documents, and filters (`documentId`) are applied inside the ANN search.
- Local development uses the `mongodb/mongodb-atlas-local` image with identical query syntax.
- An in-app fallback (cosine / BM25) keeps the app usable on plain MongoDB but does not scale beyond ~20k chunks. This is acceptable for demos only.
