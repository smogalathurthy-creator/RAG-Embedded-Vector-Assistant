// Creates the Atlas Vector Search and Atlas Search indexes for the RAG chunk collection.
// Usage: mongosh "<MONGODB_URI>" --file scripts/create-atlas-indexes.js
// Optional env: MONGODB_DATABASE (default rag_knowledge), EMBEDDING_DIMENSIONS (default 384, all-MiniLM-L6-v2)
const dbName = process.env.MONGODB_DATABASE || 'rag_knowledge';
const dimensions = parseInt(process.env.EMBEDDING_DIMENSIONS || '384', 10);
const target = db.getSiblingDB(dbName);

if (!target.getCollectionNames().includes('document_chunks')) {
  target.createCollection('document_chunks');
  print(`Created collection ${dbName}.document_chunks`);
}

const existing = target.document_chunks.getSearchIndexes().map((i) => i.name);

const indexes = [
  {
    name: 'chunk_vector_index',
    type: 'vectorSearch',
    definition: {
      fields: [
        { type: 'vector', path: 'embedding', numDimensions: dimensions, similarity: 'cosine' },
        { type: 'filter', path: 'documentId' },
        { type: 'filter', path: 'sourceDocument' }
      ]
    }
  },
  {
    name: 'chunk_text_index',
    type: 'search',
    definition: {
      mappings: {
        dynamic: false,
        fields: {
          chunkText: { type: 'string', analyzer: 'lucene.english' },
          sourceDocument: { type: 'string', analyzer: 'lucene.keyword' },
          documentId: { type: 'token' }
        }
      }
    }
  }
];

for (const index of indexes) {
  if (existing.includes(index.name)) {
    print(`Index ${index.name} already exists - skipping`);
    continue;
  }
  target.document_chunks.createSearchIndex(index);
  print(`Requested ${index.type} index ${index.name}`);
}

print('Current indexes (status becomes READY after the initial build):');
printjson(target.document_chunks.getSearchIndexes().map((i) => ({ name: i.name, type: i.type, status: i.status })));
