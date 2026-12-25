# Evaluation framework

`EvaluationService` runs every case in a golden dataset through the **same** `RagService.generateAnswer` path used by chat,
then scores the answer and the retrieved context. Results are stored in `evaluation_results` and grouped by `runId`.

## Metrics

| Metric | Question it answers | Implementation |
|---|---|---|
| **Faithfulness** | Is every claim in the answer supported by the retrieved context (no hallucination)? | LLM judge (GitHub Copilot model, JSON score 0–1). Heuristic fallback: share of answer content terms found in the context. A correct refusal scores 1.0. |
| **Relevance** | Does the answer address the question and match the expected answer? | LLM judge. Heuristic fallback: token-level F1 against the expected answer. For negative cases, 1.0 only if the model refuses. |
| **Context precision** | Are the relevant chunks ranked at the top? | Rank-aware average precision. A chunk is relevant if it covers ≥ 30% of the expected answer's key terms. |
| **Context recall** | Did retrieval surface everything needed for the expected answer? | Share of the expected answer's key terms present in the union of retrieved chunks. |

`overallScore` is the mean of the four averages. Heuristic metrics are deterministic and cost nothing, so they suit CI.
The LLM judge is closer to human judgement (RAGAS-style) and its failures fall back to the heuristic score, per case.

## Dataset format

`backend-springboot/src/main/resources/evaluation/evaluation-test-data.json`:

```json
[
  {
    "id": "hr-001",
    "question": "How many PTO days do full-time employees receive per year?",
    "expectedAnswer": "Full-time employees receive 15 PTO days annually ...",
    "expectedSources": ["HRPolicy.txt"]
  }
]
```

The bundled dataset contains 10 cases covering HR, IT security and travel policy (matching `docs/sample-data`),
plus a **negative case** whose expected answer is the refusal phrase. This checks that the assistant does not hallucinate.
To use your own dataset, set `RAG_EVAL_DATASET=file:/path/to/dataset.json` or POST custom `cases` to `/api/evaluation/run`.

## Interpreting results

| Symptom | Likely cause | Tuning |
|---|---|---|
| Low context recall | Relevant chunks not retrieved | Increase `RAG_TOP_K` / `RAG_NUM_CANDIDATES`, raise the keyword weight for exact terms |
| Low context precision | Noise ranked high | Raise `RAG_MIN_SCORE`, reduce `RAG_CHUNK_SIZE` |
| Low faithfulness | Model adds facts not in the context | Tighten the system prompt, lower temperature |
| Good context, low relevance | Answer is verbose or misses the point | Prompt tuning, compare `expectedAnswer` wording |
