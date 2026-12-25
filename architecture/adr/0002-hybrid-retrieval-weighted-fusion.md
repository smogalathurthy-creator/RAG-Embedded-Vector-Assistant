# ADR-0002: Weighted score fusion for hybrid retrieval

**Status:** Accepted

## Context
Pure vector search misses exact terms (policy codes, acronyms, numbers). Pure keyword search misses paraphrases.
Fusion options: Reciprocal Rank Fusion (rank-based), `$rankFusion` (MongoDB 8.1+), or weighted score fusion.

## Decision
`score = 0.7 × vectorScore + 0.3 × keywordScore`. The vector score is Atlas cosine normalised to [0,1]. The keyword BM25 is max-normalised per query.
Each retriever fetches `max(topK × 4, 20)` candidates, and the union is re-ranked in the application.

## Consequences
- Weights are configurable (`RAG_VECTOR_WEIGHT`, `RAG_KEYWORD_WEIGHT`) and explainable: component scores are returned to the UI.
- Score magnitudes are meaningful, so an absolute `RAG_MIN_SCORE` threshold can reject irrelevant context, which RRF cannot do.
- The fusion is a pure static function with unit tests.
