# Environment variables

All configuration is externalised (12-factor). Defaults live in `backend-springboot/src/main/resources/application.yml`.
Secrets must come from `.env` (local), GitHub secrets (CI) or Azure Key Vault references (App Service) and are never committed.

## Required

| Variable | Default | Description |
|---|---|---|
| `COPILOT_GITHUB_TOKEN` | – | GitHub token for Copilot chat: `gh auth token` or a fine-grained PAT with **Copilot Requests**. If it is empty, the SDK falls back to the logged-in `gh`/Copilot CLI user; with no login, chat returns `503`. |
| `MONGODB_URI` | `mongodb://localhost:27018/?directConnection=true` | Atlas `mongodb+srv://` string or local Atlas container |

## Security

| Variable | Default | Description |
|---|---|---|
| `JWT_SECRET` | random per start | HS256 key, ≥ 32 bytes (base64 or raw). Set it in every shared environment. |
| `JWT_ISSUER` | `rag-embedded-vector-assistant` | Issuer claim, validated on every request |
| `JWT_TTL` | `PT8H` | Token lifetime (ISO-8601 duration) |
| `APP_ADMIN_USERNAME` / `APP_ADMIN_PASSWORD` | `admin` / random (logged once) | ADMIN role: upload, delete, run evaluations |
| `APP_USER_USERNAME` / `APP_USER_PASSWORD` | `analyst` / random (logged once) | USER role: search, chat, view |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:4200,http://localhost:8081` | Comma-separated allowed origins |

## GitHub Copilot (chat) and embeddings

| Variable | Default | Description |
|---|---|---|
| `COPILOT_ENABLED` | `true` | Set to `false` to disable chat. Chat endpoints then return `503`. |
| `COPILOT_MODEL` | empty (account default) | Copilot model id, for example `claude-sonnet-5.5`, `gpt-6.1-terra`, or `auto` |
| `COPILOT_BASE_DIRECTORY` | `${java.io.tmpdir}/rag-copilot` (`/app/data/copilot` in Docker) | Copilot runtime state directory |
| `COPILOT_STARTUP_TIMEOUT` | `PT60S` | Time allowed for the runtime to start and authenticate |
| `COPILOT_REQUEST_TIMEOUT` | `PT120S` | Time allowed for one chat completion |

Embeddings use the bundled `all-MiniLM-L6-v2` model (384 dimensions, in-process), so there is nothing to configure.
The Atlas vector index `numDimensions` must be `384`. A mismatched index is updated automatically at startup; after that, re-upload your documents.

## Retrieval and RAG

| Variable | Default | Description |
|---|---|---|
| `MONGODB_DATABASE` | `rag_knowledge` | Database name |
| `RAG_STORAGE_PATH` | `./data/uploads` | Original file storage (mounted volume in Docker, `/home/data/uploads` on App Service) |
| `RAG_MAX_FILE_SIZE` | `20MB` | Max upload size |
| `RAG_CHUNK_SIZE` / `RAG_CHUNK_OVERLAP` | `500` / `100` | Characters per chunk and overlap |
| `RAG_EMBEDDING_BATCH_SIZE` | `64` | Texts per embedding API call |
| `RAG_TOP_K` | `5` | Chunks passed to the LLM |
| `RAG_NUM_CANDIDATES` | `100` | `$vectorSearch` ANN candidates |
| `RAG_MIN_SCORE` | `0.45` | Hybrid-score threshold below which a chunk is not used as context |
| `RAG_VECTOR_WEIGHT` / `RAG_KEYWORD_WEIGHT` | `0.7` / `0.3` | Hybrid ranking weights |
| `RAG_SEARCH_FALLBACK_ENABLED` | `true` | In-app cosine/BM25 fallback when Atlas indexes are unavailable |
| `RAG_MEMORY_TURNS` | `6` | Previous turns included as conversation memory |
| `RAG_QUERY_REWRITE` | `true` | Rewrite follow-up questions into standalone queries before retrieval |
| `RAG_EVAL_DATASET` | `classpath:evaluation/evaluation-test-data.json` | Golden dataset location (`file:` paths allowed) |
| `RAG_EVAL_LLM_JUDGE` | `true` | Default for LLM-as-judge in evaluation runs |
| `ATLAS_VECTOR_INDEX` / `ATLAS_SEARCH_INDEX` | `chunk_vector_index` / `chunk_text_index` | Index names |
| `ATLAS_CREATE_INDEXES` | `true` | Create missing search indexes on startup |

## Runtime and observability

| Variable | Default | Description |
|---|---|---|
| `PORT` | `8080` | HTTP port |
| `SPRING_PROFILES_ACTIVE` | – | `prod` enables ECS JSON logs and disables Swagger |
| `SWAGGER_ENABLED` | `true` (`false` in `prod`) | Swagger UI toggle |
| `LOG_LEVEL` | `INFO` | Application log level |
| `APPLICATIONINSIGHTS_CONNECTION_STRING` | – | Enables the Application Insights Java agent (runtime attach) |
| `APPLICATIONINSIGHTS_ROLE_NAME` | `rag-backend` | Cloud role name in Application Map |

## Frontend (container / Static Web App)

| Variable | Default | Description |
|---|---|---|
| `API_BASE_URL` | empty (same origin) | Written to `/config.json` at container start |
| `BACKEND_URL` | `http://backend:8080` | nginx reverse proxy upstream |
| `CLIENT_MAX_BODY_SIZE` | `25m` | nginx upload limit |
