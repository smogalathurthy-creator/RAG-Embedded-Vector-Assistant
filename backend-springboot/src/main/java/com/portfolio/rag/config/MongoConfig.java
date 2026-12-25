package com.portfolio.rag.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;

/**
 * MongoDB configuration.
 *
 * <p>Connection settings come from {@code MONGODB_URI}/{@code MONGODB_DATABASE}; auditing is enabled on the
 * application class. Atlas Search and Vector Search indexes are managed by
 * {@link com.portfolio.rag.vector.AtlasIndexInitializer}.</p>
 */
@Configuration
public class MongoConfig {

    /**
     * Optional transaction manager (requires a replica set such as Atlas or atlas-local). Disabled by default
     * because the ingestion pipeline uses compensating deletes instead of multi-document transactions.
     *
     * @param factory database factory
     * @return transaction manager
     */
    @Bean
    @ConditionalOnProperty(name = "rag.mongo.transactions-enabled", havingValue = "true")
    public MongoTransactionManager transactionManager(MongoDatabaseFactory factory) {
        return new MongoTransactionManager(factory);
    }
}
