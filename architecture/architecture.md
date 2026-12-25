# Architecture


```mermaid
flowchart LR
  user([Knowledge worker / Admin]) -->|HTTPS| ui[Angular 19 SPA<br/>Static Web Apps / nginx]
  ui -->|REST + JWT| api[Spring Boot 3.5 API<br/>LangChain4j]
  api -->|Copilot SDK chat| gpt[(GitHub Copilot model)]
  api -->|in-process| emb[(all-MiniLM-L6-v2 ONNX)]
  api -->|$vectorSearch / $search / CRUD| atlas[(MongoDB Atlas<br/>Vector Search + Atlas Search)]
  api -->|telemetry| ai[Application Insights]
  api -->|original files| fs[(File storage volume)]
```

## 2. Backend components (layered, DDD-inspired)

```mermaid
flowchart TB
  subgraph controller[controller]
    DC[DocumentController] --- SC[SearchController] --- CC[ChatController] --- EC[EvaluationController] --- MC[MetricsController] --- AC[AuthController]
  end
  subgraph service[service]
    DS[DocumentService] --> DPS[DocumentProcessingService]
    DPS --> TES[TextExtractionService<br/>PDFBox / POI / TXT]
    DPS --> TC[TextCleaner + TextChunker 500/100]
    DPS --> ES[EmbeddingService]
    RS[RagService] --> PB[PromptBuilder]
    RS --> CS[CitationService]
    RS --> CMS[ChatMemoryService]
    RS --> LLM[LlmService]
    UTS[UsageTrackingService]
    AUD[AuditService]
  end
  subgraph vector[vector]
    HS[HybridSearchService<br/>0.7·vector + 0.3·keyword] --> VS[VectorSearchService]
    HS --> KS[KeywordSearchService]
    VS --> QB[AtlasQueryBuilder]
    KS --> QB
    AII[AtlasIndexInitializer]
  end
  subgraph evaluation[evaluation]
    EVS[EvaluationService] --> EM[EvaluationMetrics]
    EVS --> J[LlmJudge]
  end
  controller --> service
  RS --> HS
  RS --> ES
  EVS --> RS
  service --> repo[(repository: Spring Data MongoDB)]
  vector --> repo
```

## 3. Ingestion pipeline

```mermaid
sequenceDiagram
  autonumber
  actor Admin
  participant API as DocumentController
  participant DS as DocumentService
  participant FS as FileStorageService
  participant DPS as DocumentProcessingService
  participant OAI as Local Embeddings (MiniLM)
  participant DB as MongoDB Atlas
  Admin->>API: POST /api/documents/upload (multipart)
  API->>DS: upload(file)
  DS->>DS: validate extension, size, magic bytes
  DS->>FS: store (UUID name) + SHA-256
  DS->>DB: duplicate check (checksum) → 409 if exists
  DS->>DB: save DocumentEntity(status=PROCESSING)
  DS->>DPS: process(document)
  DPS->>DPS: extractText() per page → clean → chunkDocument(500, 100)
  DPS->>OAI: batchCreateEmbeddings (64 per call)
  DPS->>DB: saveChunks(chunkText, embedding[384], page, source)
  DS->>DB: status=READY, chunkCount, pageCount
  DS-->>Admin: 201 DocumentResponse
  Note over DPS,DB: On failure: compensating delete of chunks and file, status=FAILED, audit event
```

## 4. RAG query flow

```mermaid
sequenceDiagram
  autonumber
  actor User
  participant CC as ChatController
  participant RS as RagService
  participant MEM as ChatMemoryService
  participant LLM as GitHub Copilot
  participant EMB as Embeddings
  participant HS as HybridSearchService
  participant DB as Atlas
  User->>CC: POST /api/chat {sessionId, question}
  CC->>RS: chat(request)
  RS->>MEM: last N turns (user-scoped)
  opt follow-up question
    RS->>LLM: rewrite into standalone query
  end
  RS->>EMB: createEmbedding(query)
  par vector
    HS->>DB: $vectorSearch (cosine, numCandidates)
  and keyword
    HS->>DB: $search (BM25, lucene.english)
  end
  HS->>HS: normalise + fuse 0.7·v + 0.3·k, top-K, minScore
  alt no relevant context
    RS-->>User: "I cannot find the answer in the uploaded documents."
  else context found
    RS->>LLM: system prompt + numbered context [1..K] + history + question
    LLM-->>RS: answer with [n] markers
    RS->>RS: CitationService maps [n] → document + page
    RS->>MEM: saveTurn(question, answer, citations, tokens, latency)
    RS-->>User: {answer, citations[], tokenUsage, responseTimeMs}
  end
```

## 5. Data model (MongoDB collections)

```mermaid
erDiagram
  documents ||--o{ document_chunks : "split into"
  documents {
    string id PK
    string documentName
    string filePath
    date uploadDate
    string uploadedBy
    string checksum UK
    string status
    int chunkCount
  }
  document_chunks {
    string id PK
    string documentId FK
    string chunkText
    double[] embedding "384-d, vector index"
    int pageNumber
    string sourceDocument
    date createdDate
  }
  chat_history {
    string id PK
    string sessionId
    string username
    string question
    string answer
    object[] citations
    date timestamp
  }
  evaluation_results {
    string id PK
    string runId
    string testQuestion
    string expectedAnswer
    string generatedAnswer
    double faithfulnessScore
    double relevanceScore
    double contextPrecision
    double contextRecall
    date timestamp
  }
  usage_events { string type  long tokens  long latencyMs  date timestamp }
  audit_events { string action  string username  string outcome  string correlationId  date timestamp }
```

## 6. Deployment

```mermaid
flowchart LR
  dev[Developer] -->|push main| gh[GitHub Actions]
  gh -->|images sha-tag| ghcr[(GHCR)]
  gh -->|OIDC| az[Azure]
  subgraph az[Azure Resource Group]
    swa[Static Web App<br/>Angular] -->|HTTPS + CORS| app[App Service Linux<br/>production slot]
    stg[staging slot] -. swap .-> app
    app -->|managed identity| kv[Key Vault]
    app --> appi[Application Insights] --> law[Log Analytics]
  end
  ghcr --> stg
  app --> atlas[(MongoDB Atlas)]
  app --> copilot[(GitHub Copilot API)]
```

## 7. Quality attributes

| Attribute | Approach |
|---|---|
| Resilience | Copilot startup and request timeouts. Atlas search falls back to in-app cosine/BM25. Compensating cleanup on ingestion failure. Graceful shutdown. |
| Scalability | Stateless API (JWT) scales horizontally. Atlas Search nodes scale independently. Embeddings are batched. |
| Observability | Correlation ID per request (MDC → logs → problem details). Micrometer + Prometheus. App Insights. Usage events. |
| Security | See [docs/security.md](../docs/security.md) |
| Testability | Pure functions for chunking, fusion and metrics. Mocked AI models. `@WebMvcTest` security slices. |
| Portability | Same images locally (Atlas Local) and in the cloud (Atlas). All config via environment. |
