package com.portfolio.rag.config;

import com.microsoft.copilot.CopilotClient;
import com.microsoft.copilot.rpc.ClientGitHubOptions;
import com.microsoft.copilot.rpc.CopilotClientMode;
import com.microsoft.copilot.rpc.CopilotClientOptions;
import com.microsoft.copilot.rpc.RuntimeConnection;
import com.portfolio.rag.service.CopilotChatModel;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * AI model wiring: GitHub Copilot (via the Copilot SDK) for chat and a local all-MiniLM-L6-v2 ONNX model for
 * embeddings.
 *
 * <p>The Copilot runtime starts lazily on the first chat request, so the application boots (health checks,
 * document listing, metrics, uploads) even when Copilot is not authenticated; chat operations then fail fast
 * with a clear 503 error.</p>
 */
@Slf4j
@Configuration
public class AiConfig {

    /** Name recorded in usage metrics for the local embedding model. */
    public static final String EMBEDDING_MODEL_NAME = "all-minilm-l6-v2";

    /**
     * Copilot SDK client in {@code EMPTY} mode (no ambient CLI tools, instructions or plugins), which is the mode
     * the SDK requires for multi-user server applications.
     *
     * @param props Copilot settings
     * @return unstarted client; closed on context shutdown
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(prefix = "copilot", name = "enabled", havingValue = "true", matchIfMissing = true)
    public CopilotClient copilotClient(CopilotProperties props) {
        Path baseDirectory = Path.of(props.baseDirectory()).toAbsolutePath();
        try {
            Files.createDirectories(baseDirectory);
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot create Copilot base directory " + baseDirectory, ex);
        }
        CopilotClientOptions options = new CopilotClientOptions()
                .setMode(CopilotClientMode.EMPTY)
                .setAutoStart(false)
                .setRuntime(RuntimeConnection.forInProcess().setBaseDirectory(baseDirectory.toString()));
        if (props.hasGithubToken()) {
            options.setGitHub(new ClientGitHubOptions().setToken(props.githubToken()));
        }
        log.info("Configuring GitHub Copilot chat (model={}, auth={}, baseDirectory={})", props.modelLabel(),
                props.hasGithubToken() ? "COPILOT_GITHUB_TOKEN" : "logged-in user / environment", baseDirectory);
        return new CopilotClient(options);
    }

    /**
     * Chat model used for answer generation, query rewriting and LLM-as-judge evaluation.
     *
     * @param client Copilot client
     * @param props  Copilot settings
     * @return Copilot-backed chat model
     */
    @Bean
    @ConditionalOnProperty(prefix = "copilot", name = "enabled", havingValue = "true", matchIfMissing = true)
    public ChatModel chatModel(CopilotClient client, CopilotProperties props) {
        return new CopilotChatModel(client, props);
    }

    /**
     * Local in-process embedding model (384 dimensions, no API key, no network calls).
     *
     * @return embedding model used for chunk and query embeddings
     */
    @Bean
    public EmbeddingModel embeddingModel() {
        EmbeddingModel model = new AllMiniLmL6V2EmbeddingModel();
        log.info("Configured local embedding model '{}' ({} dims)", EMBEDDING_MODEL_NAME, model.dimension());
        return model;
    }
}
