package com.portfolio.rag;

import com.microsoft.applicationinsights.attach.ApplicationInsights;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point for the RAG Embedded Vector Assistant backend.
 *
 * <p>Azure Application Insights is attached at runtime only when
 * {@code APPLICATIONINSIGHTS_CONNECTION_STRING} is present, so local runs stay agent-free.</p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class RagApplication {

    /**
     * Boots the Spring context.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        String aiConnection = System.getenv("APPLICATIONINSIGHTS_CONNECTION_STRING");
        if (aiConnection != null && !aiConnection.isBlank()) {
            ApplicationInsights.attach();
        }
        SpringApplication.run(RagApplication.class, args);
    }
}
