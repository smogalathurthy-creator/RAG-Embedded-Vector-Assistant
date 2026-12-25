package com.portfolio.rag.vector;

import org.bson.Document;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds Atlas aggregation pipelines. Kept separate from services so pipelines are unit-testable and
 * documented in one place (see docs/atlas/query-examples.md).
 */
public final class AtlasQueryBuilder {

    private AtlasQueryBuilder() {
    }

    /**
     * <pre>
     * [{ $vectorSearch: { index, path: "embedding", queryVector, numCandidates, limit, filter? } },
     *  { $addFields: { score: { $meta: "vectorSearchScore" } } },
     *  { $project: { embedding: 0 } }]
     * </pre>
     *
     * @param indexName     vector index name
     * @param queryVector   query embedding
     * @param numCandidates ANN candidates
     * @param limit         results to return
     * @param documentIds   optional document filter
     * @return aggregation pipeline
     */
    public static List<Document> vectorSearch(String indexName, List<Double> queryVector, int numCandidates,
                                              int limit, List<String> documentIds) {
        Document stage = new Document("index", indexName)
                .append("path", "embedding")
                .append("queryVector", queryVector)
                .append("numCandidates", Math.max(numCandidates, limit))
                .append("limit", limit);
        if (documentIds != null && !documentIds.isEmpty()) {
            stage.append("filter", new Document("documentId", new Document("$in", documentIds)));
        }
        List<Document> pipeline = new ArrayList<>();
        pipeline.add(new Document("$vectorSearch", stage));
        pipeline.add(new Document("$addFields", new Document("score", new Document("$meta", "vectorSearchScore"))));
        pipeline.add(new Document("$project", new Document("embedding", 0)));
        return pipeline;
    }

    /**
     * <pre>
     * [{ $search: { index, compound: { must: [{ text: { query, path: "chunkText" } }], filter?: [...] } } },
     *  { $limit: limit },
     *  { $addFields: { score: { $meta: "searchScore" } } },
     *  { $project: { embedding: 0 } }]
     * </pre>
     *
     * @param indexName   search index name
     * @param query       keyword query
     * @param limit       results to return
     * @param documentIds optional document filter
     * @return aggregation pipeline
     */
    public static List<Document> keywordSearch(String indexName, String query, int limit, List<String> documentIds) {
        Document compound = new Document("must", List.of(
                new Document("text", new Document("query", query).append("path", "chunkText"))));
        if (documentIds != null && !documentIds.isEmpty()) {
            compound.append("filter", List.of(
                    new Document("in", new Document("path", "documentId").append("value", documentIds))));
        }
        List<Document> pipeline = new ArrayList<>();
        pipeline.add(new Document("$search", new Document("index", indexName).append("compound", compound)));
        pipeline.add(new Document("$limit", limit));
        pipeline.add(new Document("$addFields", new Document("score", new Document("$meta", "searchScore"))));
        pipeline.add(new Document("$project", new Document("embedding", 0)));
        return pipeline;
    }
}
