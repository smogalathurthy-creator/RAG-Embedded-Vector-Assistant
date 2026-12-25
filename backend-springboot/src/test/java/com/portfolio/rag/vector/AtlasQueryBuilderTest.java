package com.portfolio.rag.vector;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AtlasQueryBuilderTest {

    @Test
    void buildsVectorSearchPipelineWithFilter() {
        List<Document> pipeline = AtlasQueryBuilder.vectorSearch("idx", List.of(0.1, 0.2), 100, 5, List.of("d1"));
        Document stage = pipeline.getFirst().get("$vectorSearch", Document.class);
        assertThat(stage.getString("index")).isEqualTo("idx");
        assertThat(stage.getString("path")).isEqualTo("embedding");
        assertThat(stage.getInteger("numCandidates")).isEqualTo(100);
        assertThat(stage.getInteger("limit")).isEqualTo(5);
        assertThat(stage.get("filter", Document.class).toJson()).contains("$in").contains("d1");
        assertThat(pipeline.get(1).toJson()).contains("vectorSearchScore");
        assertThat(pipeline.get(2).toJson()).contains("\"embedding\": 0");
    }

    @Test
    void numCandidatesIsNeverBelowLimit() {
        Document stage = AtlasQueryBuilder.vectorSearch("idx", List.of(0.1), 10, 50, null)
                .getFirst().get("$vectorSearch", Document.class);
        assertThat(stage.getInteger("numCandidates")).isEqualTo(50);
        assertThat(stage.containsKey("filter")).isFalse();
    }

    @Test
    void buildsKeywordSearchPipeline() {
        List<Document> pipeline = AtlasQueryBuilder.keywordSearch("text", "pto days", 10, null);
        String json = pipeline.getFirst().toJson();
        assertThat(json).contains("$search").contains("chunkText").contains("pto days");
        assertThat(pipeline.get(1).getInteger("$limit")).isEqualTo(10);
        assertThat(pipeline.get(2).toJson()).contains("searchScore");
    }

    @Test
    void indexDefinitionsMatchEmbeddingDimensions() {
        assertThat(AtlasIndexDefinitions.vectorIndex(384).toJson())
                .contains("\"numDimensions\": 384").contains("cosine");
        assertThat(AtlasIndexDefinitions.searchIndex().toJson()).contains("lucene.english");
    }

    @Test
    void readsVectorDimensionsFromIndexDescription() {
        Document description = new Document("name", "chunk_vector_index")
                .append("latestDefinition", AtlasIndexDefinitions.vectorIndex(1536));
        assertThat(AtlasIndexDefinitions.vectorDimensions(description)).isEqualTo(1536);
        assertThat(AtlasIndexDefinitions.vectorDimensions(new Document("name", "x"))).isNull();
        assertThat(AtlasIndexDefinitions.vectorDimensions(null)).isNull();
    }
}
