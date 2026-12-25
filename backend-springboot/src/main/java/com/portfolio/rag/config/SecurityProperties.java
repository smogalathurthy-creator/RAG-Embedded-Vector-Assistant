package com.portfolio.rag.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

/**
 * Security settings bound from {@code security.*}. Secrets are injected through environment variables only.
 */
@Validated
@ConfigurationProperties(prefix = "security")
public record SecurityProperties(@Valid @NotNull Jwt jwt, @Valid @NotNull Users users, @Valid @NotNull Cors cors) {

    /** JWT signing configuration. */
    public record Jwt(String secret, @NotBlank String issuer, @NotNull Duration ttl) { }

    /** Bootstrap users (replace with Entra ID / OIDC in production, see docs/security.md). */
    public record Users(@NotBlank String adminUsername, String adminPassword,
                        @NotBlank String userUsername, String userPassword) { }

    /** Allowed browser origins. */
    public record Cors(List<String> allowedOrigins) { }
}
