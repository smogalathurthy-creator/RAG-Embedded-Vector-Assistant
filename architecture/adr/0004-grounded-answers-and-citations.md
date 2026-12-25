# ADR-0004: Grounded answers with numbered citations and a refusal contract

**Status:** Accepted

## Context
Enterprise users need verifiable answers, and hallucinated policy answers carry compliance risk.

## Decision
- Context chunks are numbered `[1]..[K]` with document and page. The model must cite `[n]` and answer only from context.
- If no chunk passes `RAG_MIN_SCORE`, the LLM is **not called** and the fixed refusal is returned:
  "I cannot find the answer in the uploaded documents."
- `CitationService` maps cited markers back to document and page (deduplicated). Refusals carry no citations.

## Consequences
- Lower cost and zero hallucination risk on out-of-scope questions.
- The evaluation dataset includes negative cases that assert the refusal.
