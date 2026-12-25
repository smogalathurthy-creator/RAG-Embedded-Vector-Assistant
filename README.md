# RAG Embedded Vector Assistant

> Chat with your organisation's documents. Answers are grounded only in your knowledge base and include page-level citations, measurable quality, and full observability.

![Java](https://img.shields.io/badge/Java-21-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F) ![LangChain4j](https://img.shields.io/badge/LangChain4j-1.x-blue) ![Angular](https://img.shields.io/badge/Angular-19-DD0031) ![MongoDB Atlas](https://img.shields.io/badge/MongoDB-Atlas%20Vector%20Search-47A248) ![GitHub Copilot](https://img.shields.io/badge/GitHub%20Copilot-SDK-000000) ![Azure](https://img.shields.io/badge/Azure-App%20Service%20%7C%20SWA-0078D4)

---

## Project overview

A production-style **Retrieval Augmented Generation (RAG)** platform that lets you:

1. **Upload** PDF, DOCX and TXT documents (drag & drop, progress, duplicate detection)
2. **Extract → clean → chunk** text (500 characters, 100 overlap, boundary-aware, page-tracked)
3. **Embed** chunks locally with `all-MiniLM-L6-v2` (384-d, in-process ONNX, no API key)
4. **Store vectors** in MongoDB Atlas
5. **Search** with Atlas Vector Search, Atlas Search (BM25) or **hybrid** `0.7 × vector + 0.3 × keyword`
6. **Chat** with a GitHub Copilot model (via the Copilot SDK for Java) over your knowledge base, with multi-turn memory and query rewriting
7. **See citations** (document + page + snippet) for every answer
8. **Evaluate** retrieval and answer quality: faithfulness, relevance, context precision, context recall
9. **Monitor** questions, latency, token usage and embedding requests

## Architecture

```mermaid
flowchart LR
  user([User]) --> ui[Angular 19 + Material<br/>Static Web Apps / nginx]
  ui -->|REST + JWT| api
  subgraph api[Spring Boot 3.5 · Java 21]
    direction TB
    ctrl[Controllers + Spring Security] --> ingest[Ingestion<br/>PDFBox · POI · Chunker]
    ctrl --> rag[RagService<br/>Prompt · Memory · Citations]
    ctrl --> evalsvc[Evaluation]
    rag --> hybrid[HybridSearchService<br/>0.7·vector + 0.3·keyword]
    ingest --> embsvc[EmbeddingService]
    rag --> embsvc
  end
  embsvc -->|LangChain4j| emb[(all-MiniLM-L6-v2<br/>local ONNX)]
  rag -->|Copilot SDK| gpt[(GitHub Copilot<br/>chat model)]
  hybrid -->|$vectorSearch| atlas[(MongoDB Atlas<br/>Vector Search + Atlas Search)]
  hybrid -->|$search| atlas
  ingest --> atlas
  api --> appi[Application Insights]
```

**RAG flow:** Question → (rewrite if follow-up) → Embedding → Vector + Keyword search → Fuse & threshold → Build prompt with numbered context → GitHub Copilot → Map `[n]` citations → Persist turn → Response.

More diagrams (ingestion and chat sequences, data model, deployment) are in [`architecture/architecture.md`](architecture/architecture.md). Design decisions are in [`architecture/adr`](architecture/adr).

## Tech stack

| Layer | Technology |
|---|---|
| Frontend | Angular 19 (standalone, signals), Angular Material 3, RxJS, Chart.js, TypeScript |
| Backend | Java 21, Spring Boot 3.5, Spring Security (JWT resource server), Spring Data MongoDB, Bean Validation, Lombok, springdoc OpenAPI |
| AI | LangChain4j 1.x, GitHub Copilot SDK for Java (chat), all-MiniLM-L6-v2 local embeddings (384-d) |
| Data | MongoDB Atlas, Atlas Vector Search (HNSW / cosine), Atlas Search (Lucene BM25) |
| Documents | Apache PDFBox 3, Apache POI 5 |
| Ops | Docker, Docker Compose, Azure App Service, Azure Static Web Apps, Key Vault, Application Insights, GitHub Actions, Bicep |

## Repository layout

```
rag-embedded-vector-assistant/
├── backend-springboot/        Spring Boot API (config, controller, service, repository, model, dto,
│                              mapper, vector, security, evaluation, exception) + tests
├── frontend-angular/          Angular 19 app (core services/interceptors/guards, layout, features, shared)
├── docs/                      API, Atlas indexes & queries, evaluation, security, deployment, env vars, sample data
├── architecture/              Mermaid diagrams + ADRs
├── docker/                    Compose overrides (Atlas cloud, dev infra)
├── scripts/                   start-local, seed data, Atlas index creation, API samples, Azure deploy
├── github-actions/            CI/CD documentation (workflow lives in .github/workflows)
├── infra/                     Azure Bicep (App Service, SWA, Key Vault, App Insights)
├── docker-compose.yml         One-command local stack
└── .env.example               All configuration variables
```

## Quick start (Docker, about 3 minutes)

Prerequisites: Docker Desktop 4.x and a GitHub account with an active Copilot subscription.

```bash
cp .env.example .env
# edit .env → COPILOT_GITHUB_TOKEN=<gh auth token output>   APP_ADMIN_PASSWORD=<choose one>   JWT_SECRET=$(openssl rand -base64 48)
docker compose up --build
```

| URL | What |
|---|---|
| http://localhost:4200 | Angular UI (log in as `admin` / your `APP_ADMIN_PASSWORD`) |
| http://localhost:8080/swagger-ui.html | Swagger UI |
| http://localhost:8080/actuator/health | Health |

Load the demo knowledge base (3 policy documents) and run the evaluation suite:

```bash
./scripts/seed-sample-docs.sh
```

Then ask in **Chat Assistant**: *"What are PTO policies?"*, followed by *"Can I carry them over?"*.

> The compose stack uses `mongodb/mongodb-atlas-local`, which supports `$vectorSearch`, `$search` and search index management locally. To use your **Atlas cloud** cluster instead, set `MONGODB_URI=mongodb+srv://...` and run
> `docker compose -f docker-compose.yml -f docker/docker-compose.atlas.yml up --build`.

## Local development (without Docker for the apps)

```bash
# 1. Database (Atlas Local) - or use your Atlas cluster URI
docker compose -f docker/docker-compose.dev.yml up -d

# 2. Backend (Java 21, Maven 3.9+)
cd backend-springboot
export APP_ADMIN_PASSWORD=ChangeMe123!   # Copilot uses your `gh` login; or set COPILOT_GITHUB_TOKEN
export MONGODB_URI='mongodb://localhost:27018/?directConnection=true'   # dev Mongo host port (MONGO_PORT)
mvn spring-boot:run            # http://localhost:8080

# 3. Frontend (Node 20+/22)
cd frontend-angular
npm install
npm start                      # http://localhost:4200 (proxies /api to :8080)
```

Tests:

```bash
cd backend-springboot && mvn test                      # 89 unit / slice tests
cd frontend-angular && npm run test:ci                  # Karma + headless Chrome
```

## Environment variables

Only two values are required:

| Variable | Example |
|---|---|
| `COPILOT_GITHUB_TOKEN` | output of `gh auth token`, or a fine-grained PAT with **Copilot Requests** |
| `MONGODB_URI` | `mongodb+srv://user:pass@cluster0.xxxxx.mongodb.net/?retryWrites=true&w=majority` |

Recommended: `JWT_SECRET`, `APP_ADMIN_PASSWORD`, `APP_USER_PASSWORD`. If the passwords are unset, random ones are generated and logged once at startup.
The full reference with defaults (chunking, weights, thresholds, memory, evaluation, observability) is in [`docs/environment-variables.md`](docs/environment-variables.md).

## MongoDB Atlas setup

1. Create a cluster at [cloud.mongodb.com](https://cloud.mongodb.com). M0 (free) works for demos; M10+ is recommended for production.
2. **Database Access** → add a user with `readWrite` on `rag_knowledge`.
3. **Network Access** → add your IP (local) or the App Service outbound IPs (Azure).
4. **Connect → Drivers** → copy the `mongodb+srv://` string into `MONGODB_URI`.
5. **Indexes:** created automatically at startup (`ATLAS_CREATE_INDEXES=true`). Alternatively:
   - mongosh: `mongosh "$MONGODB_URI" --file scripts/create-atlas-indexes.js`
   - Atlas UI → *Atlas Search → Create Index → JSON editor* on `rag_knowledge.document_chunks`, using
     [`docs/atlas/vector-index.json`](docs/atlas/vector-index.json) (Vector Search) and [`docs/atlas/search-index.json`](docs/atlas/search-index.json) (Atlas Search).

Vector index definition:

```json
{
  "fields": [
    { "type": "vector", "path": "embedding", "numDimensions": 384, "similarity": "cosine" },
    { "type": "filter", "path": "documentId" },
    { "type": "filter", "path": "sourceDocument" }
  ]
}
```

Query examples (`$vectorSearch`, `$search`, hybrid, `$rankFusion`) are in [`docs/atlas/query-examples.md`](docs/atlas/query-examples.md).

> If the indexes are missing or still building, the app falls back to in-app cosine / BM25 so it keeps working. A warning is logged.

## GitHub Copilot setup

Chat, query rewriting and the LLM judge run through the [GitHub Copilot SDK for Java](https://github.com/github/copilot-sdk-java). The SDK starts an in-process Copilot runtime in a hardened mode: no tools, all permission requests rejected, and a replaced system prompt.

1. You need an active GitHub Copilot subscription. Requests count against your Copilot plan's premium-request allowance.
2. Authenticate with **one** of these:
   - `COPILOT_GITHUB_TOKEN=$(gh auth token)` (OAuth token from the GitHub CLI)
   - a fine-grained PAT with the **Copilot Requests** permission (use this for servers and CI)
   - nothing, when running locally with `mvn spring-boot:run`: the SDK reuses your `gh` / Copilot CLI login
3. Optional: `COPILOT_MODEL` (for example `claude-sonnet-5.5`, `gpt-6.1-terra`, or `auto`). Leave it empty to use your account default.
4. Copilot does not expose `temperature` or `max_tokens`. Grounding comes from the system prompt and the citation contract.
5. The platform-specific runtime is selected automatically by Maven profile (`linux-x64`, `linux-arm64`, `darwin-*`, `win32-x64`). To override it, use `-Dcopilot.runtime.classifier=...`.

**Embeddings** run locally with `all-MiniLM-L6-v2` (384 dimensions), so no key or network call is needed.
If you are upgrading from the 1536-d OpenAI index, the app updates the Atlas vector index definition at startup. **Re-upload your documents** so their chunks get re-embedded.
The **Monitoring** page tracks Copilot token consumption.

## Docker instructions

| Command | Purpose |
|---|---|
| `docker compose up --build` | Build and start MongoDB Atlas Local, backend and frontend |
| `docker compose up -d` / `docker compose logs -f backend` | Detached / follow logs |
| `docker compose down` | Stop (data kept in volumes) |
| `docker compose down -v` | Stop and delete all data |
| `./scripts/start-local.sh` | Validates `.env`, starts the stack, waits for health |

Images are multi-stage, run as **non-root**, and include health checks. The backend uses a layered Spring Boot JAR. The frontend nginx reverse-proxies `/api` (same origin, no CORS) and writes `config.json` at runtime from `API_BASE_URL`.

## Deployment guide (Azure)

```bash
export RESOURCE_GROUP=rg-rag-embedded-vector LOCATION=eastus2 \
       BACKEND_IMAGE=ghcr.io/<owner>/rag-embedded-vector-backend:latest \
       COPILOT_GITHUB_TOKEN=<fine-grained PAT> MONGODB_URI='mongodb+srv://...' APP_ADMIN_PASSWORD='<strong>'
./scripts/deploy-azure.sh      # Bicep: App Service (+staging slot), Static Web App, Key Vault, App Insights
```

Then configure the GitHub secrets and variables in [`github-actions/README.md`](github-actions/README.md). Each push to `main`:
**build Angular → build & test Spring Boot → validate Bicep → build & push Docker images → deploy API to staging slot → health gate → swap → deploy UI to Static Web Apps.**

Full guide with rollback procedures and KQL queries: [`docs/deployment.md`](docs/deployment.md).

## Sample API requests

```bash
# Login
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"<APP_ADMIN_PASSWORD>"}' | jq -r .accessToken)

# Upload
curl -X POST localhost:8080/api/documents/upload -H "Authorization: Bearer $TOKEN" \
  -F file=@docs/sample-data/HRPolicy.txt

# Hybrid search
curl -X POST localhost:8080/api/search -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"query":"PTO carry over","topK":5,"mode":"HYBRID"}'

# Chat
curl -X POST localhost:8080/api/chat -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"sessionId":"123","question":"What are PTO policies?"}'
```

Example response:

```json
{
  "answer": "Full-time employees receive 15 PTO days annually, rising to 20 days after five years of service. Up to 5 unused days may be carried over into the next year [1].",
  "citations": [
    { "document": "HRPolicy.txt", "page": 1, "documentId": "665f...", "chunkId": "665f...", "snippet": "Full-time employees receive 15 PTO days annually during their first five years...", "score": 0.83 }
  ],
  "sessionId": "123",
  "responseTimeMs": 1840,
  "tokenUsage": { "inputTokens": 1210, "outputTokens": 64, "totalTokens": 1274 },
  "answeredFromContext": true
}
```

```bash
# Evaluation & metrics
curl -X POST localhost:8080/api/evaluation/run -H "Authorization: Bearer $TOKEN"
curl localhost:8080/api/evaluation/results -H "Authorization: Bearer $TOKEN"
curl localhost:8080/api/metrics -H "Authorization: Bearer $TOKEN"
```

More examples: [`docs/sample-requests.http`](docs/sample-requests.http), [`scripts/api-samples.sh`](scripts/api-samples.sh), and the full endpoint table in [`docs/api.md`](docs/api.md).

## Portfolio highlights

- **End-to-end RAG** built from explicit, testable steps (no black-box chain): ingestion, retrieval, prompting, citations, memory, evaluation.
- **Hybrid retrieval** on a single datastore: Atlas Vector Search + Atlas Search with weighted fusion and an absolute relevance threshold.
- **Grounded by contract**: if no chunk passes the threshold the LLM is never called, and the fixed refusal is returned (no hallucination, no cost).
- **Measurable quality**: an evaluation framework with four metrics, LLM-as-judge plus a deterministic fallback, a golden dataset with negative cases, and run history charts.
- **Enterprise security**: JWT + RBAC, login lockout, upload magic-byte validation, prompt-injection guard, audit trail, CSP, Key Vault, non-root containers.
- **Operability**: correlation IDs end to end, RFC 7807 errors, Micrometer/Prometheus, Application Insights, usage and token metrics, health probes.
- **Delivery**: one-command Docker stack, Bicep IaC, GitHub Actions with OIDC, blue/green slot swap and documented rollback.

## Interview talking points

1. **Why hybrid search?** Embeddings capture meaning but blur exact tokens such as policy IDs, numbers and acronyms. BM25 captures those. Weighted fusion keeps magnitudes, so a min-score cutoff works; RRF only keeps ranks. *(ADR-0002)*
2. **Chunking trade-offs:** 500 characters with 100 overlap balances retrieval precision against context completeness. Boundary-aware splitting avoids cutting sentences, and page numbers survive chunking so citations stay accurate.
3. **Score normalisation:** Atlas cosine is `(1+cos)/2`. BM25 is unbounded, so it is max-normalised per query before fusion.
4. **Hallucination control:** grounded-only system prompt, numbered context, mandatory `[n]` citations, refusal contract, and a faithfulness metric that tracks regressions.
5. **Multi-turn memory:** follow-ups like "can I carry them over?" are rewritten into standalone queries before retrieval. Otherwise the vector search would embed a pronoun.
6. **Evaluating RAG:** context precision and recall isolate *retrieval* problems; faithfulness and relevance isolate *generation* problems. The fix differs (tune topK and weights vs. tune the prompt).
7. **Cost and latency:** batched embeddings, skipping the LLM when context is empty, token accounting per request type, and `numCandidates` tuning for the ANN recall/latency trade-off.
8. **Security for LLM apps:** OWASP LLM Top 10 coverage (prompt injection, sensitive data disclosure, unbounded consumption) on top of classic OWASP controls.
9. **Resilience:** bounded Copilot request timeouts, an in-app search fallback, compensating cleanup on failed ingestion, and readiness gates before slot swap.
10. **Scaling further:** asynchronous ingestion via a queue (Service Bus), semantic caching of answers, re-ranking with a cross-encoder, Atlas Search Nodes, and Entra ID SSO.

## License

MIT, for portfolio and educational use. The sample policy documents are fictional.
