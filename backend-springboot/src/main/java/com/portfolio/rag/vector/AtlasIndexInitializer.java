package com.portfolio.rag.vector;

import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.SearchIndexModel;
import com.mongodb.client.model.SearchIndexType;
import com.portfolio.rag.config.RagProperties;
import dev.langchain4j.model.embedding.EmbeddingModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Creates the Atlas Search and Atlas Vector Search indexes on startup when missing.
 *
 * <p>Works with MongoDB Atlas (M10+ or Flex/M0 where supported) and the {@code mongodb/mongodb-atlas-local}
 * container used by docker compose. On a plain MongoDB server index creation fails gracefully and the
 * application continues using the in-application retrieval fallback.</p>
 *
 * <p>If an existing vector index was built for a different embedding size (for example 1536-d OpenAI vectors),
 * it is updated to the current model's dimensions. Previously ingested documents must then be re-uploaded so
 * their chunks are re-embedded.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AtlasIndexInitializer {

    private final MongoTemplate mongoTemplate;
    private final RagProperties ragProperties;
    private final EmbeddingModel embeddingModel;

    /** Ensures indexes exist once the application is ready. */
    @EventListener(ApplicationReadyEvent.class)
    public void ensureIndexes() {
        if (!ragProperties.atlas().createIndexesOnStartup()) {
            log.info("Atlas index creation on startup disabled");
            return;
        }
        try {
            if (!mongoTemplate.collectionExists(AtlasIndexDefinitions.CHUNK_COLLECTION)) {
                mongoTemplate.createCollection(AtlasIndexDefinitions.CHUNK_COLLECTION);
            }
            MongoCollection<Document> collection = mongoTemplate.getCollection(AtlasIndexDefinitions.CHUNK_COLLECTION);
            Map<String, Document> existing = new HashMap<>();
            collection.listSearchIndexes().forEach(doc -> existing.put(doc.getString("name"), doc));
            int dimensions = embeddingModel.dimension();

            List<SearchIndexModel> toCreate = new ArrayList<>();
            String vectorName = ragProperties.atlas().vectorIndexName();
            String searchName = ragProperties.atlas().searchIndexName();
            if (!existing.containsKey(vectorName)) {
                toCreate.add(new SearchIndexModel(vectorName, AtlasIndexDefinitions.vectorIndex(dimensions),
                        SearchIndexType.vectorSearch()));
            } else {
                Integer current = AtlasIndexDefinitions.vectorDimensions(existing.get(vectorName));
                if (current != null && current != dimensions) {
                    collection.updateSearchIndex(vectorName, AtlasIndexDefinitions.vectorIndex(dimensions));
                    log.warn("Vector index '{}' had {} dimensions; updated to {} for the current embedding model. "
                            + "Re-upload existing documents so their chunks are re-embedded.", vectorName, current,
                            dimensions);
                }
            }
            if (!existing.containsKey(searchName)) {
                toCreate.add(new SearchIndexModel(searchName, AtlasIndexDefinitions.searchIndex(),
                        SearchIndexType.search()));
            }
            if (toCreate.isEmpty()) {
                log.info("Atlas indexes '{}' and '{}' already exist", vectorName, searchName);
                return;
            }
            List<String> created = collection.createSearchIndexes(toCreate);
            log.info("Requested creation of Atlas indexes {} (they become queryable once built)", created);
        } catch (MongoException | UnsupportedOperationException ex) {
            log.warn("Atlas Search indexes could not be created ({}). Retrieval will use the in-application "
                    + "fallback when enabled. Create indexes manually with scripts/create-atlas-indexes.js",
                    ex.getMessage());
        }
    }
}
