# REST API reference

The interactive OpenAPI documentation is at `http://localhost:8080/swagger-ui.html` (spec: `/v3/api-docs`).
All `/api/**` endpoints except login require `Authorization: Bearer <jwt>`. Errors use RFC 7807 `application/problem+json`
and include a `correlationId` that matches the `X-Correlation-Id` response header and the server logs.

| Method | Path | Role | Description |
|---|---|---|---|
| POST | `/api/auth/login` | public | Returns a JWT. Locks out for 15 minutes after 5 failed attempts. |
| GET | `/api/auth/me` | USER | Current user and roles |
| POST | `/api/documents/upload` | ADMIN | Multipart `file` (PDF/DOCX/TXT ≤ 20 MB). Extract → chunk → embed → store. `201` |
| GET | `/api/documents` | USER | List documents |
| GET | `/api/documents/{id}` | USER | Document details |
| DELETE | `/api/documents/{id}` | ADMIN | Delete document, chunks and file. `204` |
| POST | `/api/search` | USER | Retrieval only: `{query, topK, mode: VECTOR\|KEYWORD\|HYBRID, documentIds}` |
| POST | `/api/chat` | USER | RAG answer with citations: `{sessionId, question}` |
| GET | `/api/chat/sessions` | USER | The caller's conversation sessions |
| GET | `/api/chat/history/{sessionId}` | USER | Conversation history |
| DELETE | `/api/chat/history/{sessionId}` | USER | Clear a session |
| POST | `/api/evaluation/run` | ADMIN | Run the bundled dataset (empty body) or custom `cases` |
| GET | `/api/evaluation/results?runId=&limit=` | USER | Per-question results |
| GET | `/api/evaluation/runs` | USER | Run summaries |
| GET | `/api/evaluation/dataset` | USER | Golden dataset |
| GET | `/api/metrics?days=14` | USER | Usage KPIs and daily trends |
| GET | `/api/metrics/trends?days=14` | USER | Daily trend series |
| GET | `/actuator/health` | public | Liveness and readiness (`/actuator/health/liveness`, `/readiness`) |
| GET | `/actuator/prometheus` | ADMIN | Micrometer metrics |

## Status codes

| Code | Meaning |
|---|---|
| 400 | Validation error (`errors` map) or invalid file |
| 401 / 403 | Missing or invalid token / insufficient role |
| 404 | Resource not found |
| 409 | Duplicate document (same SHA-256); `existingDocumentId` is returned |
| 413 | Upload too large |
| 422 | Document could not be processed (e.g. no extractable text) |
| 429 | Login temporarily locked |
| 503 | GitHub Copilot or the embedding model is disabled, unauthenticated, or unavailable |

See [`sample-requests.http`](sample-requests.http) for runnable examples.
