# MongoDB Atlas query examples

These pipelines are exactly what `AtlasQueryBuilder` generates at runtime. Run them in `mongosh` against the `rag_knowledge` database.

## 1. Vector search (`VectorSearchService.semanticSearch`)

```javascript
// queryVector = all-MiniLM-L6-v2 embedding of the question (384 floats)
db.document_chunks.aggregate([
  {
    $vectorSearch: {
      index: "chunk_vector_index",
      path: "embedding",
      queryVector: queryVector,
      numCandidates: 100,   // ANN candidates (HNSW); ~10-20x limit is a good trade-off
      limit: 5
    }
  },
  { $addFields: { score: { $meta: "vectorSearchScore" } } },   // cosine mapped to [0,1]: (1 + cos) / 2
  { $project: { embedding: 0 } }
])
```

## 2. Vector search restricted to documents (pre-filter)

```javascript
db.document_chunks.aggregate([
  {
    $vectorSearch: {
      index: "chunk_vector_index",
      path: "embedding",
      queryVector: queryVector,
      numCandidates: 100,
      limit: 5,
      filter: { documentId: { $in: ["665f1c...", "665f1d..."] } }   // requires "filter" field in index
    }
  },
  { $addFields: { score: { $meta: "vectorSearchScore" } } },
  { $project: { embedding: 0 } }
])
```

## 3. Keyword search with Atlas Search (`KeywordSearchService`)

```javascript
db.document_chunks.aggregate([
  {
    $search: {
      index: "chunk_text_index",
      compound: {
        must: [{ text: { query: "PTO carry over", path: "chunkText" } }],
        filter: [{ in: { path: "documentId", value: ["665f1c..."] } }]   // optional
      }
    }
  },
  { $limit: 20 },
  { $addFields: { score: { $meta: "searchScore" } } },   // BM25 - unbounded, max-normalised in app
  { $project: { embedding: 0 } }
])
```

## 4. Hybrid retrieval (`HybridSearchService`)

The service runs (1) and (3) with `candidates = max(topK × 4, 20)`, then fuses in the application:

```
keywordNorm = keywordScore / max(keywordScore in result set)
score       = 0.7 × vectorScore + 0.3 × keywordNorm
```

Application-side fusion was chosen over `$rankFusion` (MongoDB 8.1+) so weights are configurable
(`RAG_VECTOR_WEIGHT`, `RAG_KEYWORD_WEIGHT`), raw score components are returned to the UI, and the logic is unit-testable.
An equivalent server-side form on 8.1+:

```javascript
db.document_chunks.aggregate([
  { $rankFusion: {
      input: { pipelines: {
        vector:  [ { $vectorSearch: { index: "chunk_vector_index", path: "embedding", queryVector, numCandidates: 100, limit: 20 } } ],
        keyword: [ { $search: { index: "chunk_text_index", text: { query: "PTO carry over", path: "chunkText" } } }, { $limit: 20 } ]
      } },
      combination: { weights: { vector: 0.7, keyword: 0.3 } }
  } },
  { $limit: 5 },
  { $project: { embedding: 0 } }
])
```

## 5. Index management

```javascript
db.document_chunks.getSearchIndexes()
db.document_chunks.updateSearchIndex("chunk_vector_index", { fields: [ /* ... */ ] })
db.document_chunks.dropSearchIndex("chunk_text_index")
```

Indexes are created automatically on startup when `ATLAS_CREATE_INDEXES=true`, or manually via
[`scripts/create-atlas-indexes.js`](../../scripts/create-atlas-indexes.js).
