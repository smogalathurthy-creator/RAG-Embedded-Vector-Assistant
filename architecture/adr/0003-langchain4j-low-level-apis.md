# ADR-0003: LangChain4j model APIs with an explicit RAG pipeline

**Status:** Accepted

## Context
LangChain4j offers high-level `AiServices` + `ContentRetriever` and low-level `ChatModel` / `EmbeddingModel` APIs.

## Decision
Use the low-level model APIs and implement retrieval, prompt construction, citation mapping and memory in our own services.

## Consequences
- Full control over hybrid retrieval, score thresholds, citation numbering, token accounting and auditing.
- Each step is unit-testable with mocked models.
- The provider can be swapped by changing only `AiConfig`. Chat currently uses `CopilotChatModel`, a LangChain4j `ChatModel` adapter over the GitHub Copilot SDK. Embeddings use the local all-MiniLM-L6-v2 model.
- More code than `AiServices`. This is intentional for transparency in an enterprise / portfolio context.
