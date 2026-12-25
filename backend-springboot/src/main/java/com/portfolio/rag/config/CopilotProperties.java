package com.portfolio.rag.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Externalised GitHub Copilot SDK configuration (12-factor: all values come from the environment).
 *
 * @param enabled        registers the Copilot chat model; when false AI chat endpoints return 503
 * @param githubToken    GitHub token with a Copilot entitlement (fine-grained PAT with the "Copilot Requests"
 *                       permission, or an OAuth token such as {@code gh auth token}). When blank the runtime falls
 *                       back to the logged-in user ({@code gh} CLI / Copilot CLI login) and the
 *                       {@code COPILOT_GITHUB_TOKEN}, {@code GH_TOKEN} and {@code GITHUB_TOKEN} variables. Never logged.
 * @param model          Copilot model id (e.g. {@code claude-sonnet-5.5}); blank uses the account's default model
 * @param baseDirectory  writable directory where the Copilot runtime persists per-session state
 * @param startupTimeout maximum time to start the Copilot runtime and verify authentication
 * @param requestTimeout maximum time to wait for a single chat completion
 */
@Validated
@ConfigurationProperties(prefix = "copilot")
public record CopilotProperties(
        boolean enabled,
        String githubToken,
        String model,
        @NotBlank String baseDirectory,
        @NotNull Duration startupTimeout,
        @NotNull Duration requestTimeout) {

    /** Label recorded in usage metrics when no explicit model is configured. */
    public static final String DEFAULT_MODEL_LABEL = "copilot-default";

    /**
     * @return true when an explicit GitHub token is configured
     */
    public boolean hasGithubToken() {
        return githubToken != null && !githubToken.isBlank();
    }

    /**
     * @return configured model id or {@code null} to let Copilot choose its default
     */
    public String modelOrNull() {
        return model == null || model.isBlank() ? null : model.trim();
    }

    /**
     * @return model name for metrics and logs
     */
    public String modelLabel() {
        String configured = modelOrNull();
        return configured == null ? DEFAULT_MODEL_LABEL : configured;
    }

    /** Masks the token so it never leaks through logs or actuator output. */
    @Override
    public String toString() {
        return "CopilotProperties[enabled=" + enabled + ", githubToken=" + (hasGithubToken() ? "****" : "<unset>")
                + ", model=" + modelLabel() + ", baseDirectory=" + baseDirectory + ", startupTimeout=" + startupTimeout
                + ", requestTimeout=" + requestTimeout + "]";
    }
}
