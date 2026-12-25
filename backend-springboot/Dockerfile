# syntax=docker/dockerfile:1.7
# ---------- Build stage ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY src ./src
ARG SKIP_TESTS=true
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests=${SKIP_TESTS} \
    && java -Djarmode=tools -jar target/rag-assistant.jar extract --layers --destination target/extracted

# ---------- Runtime stage ----------
FROM eclipse-temurin:21-jre
LABEL org.opencontainers.image.title="rag-embedded-vector-backend" \
      org.opencontainers.image.description="Spring Boot + LangChain4j RAG API (GitHub Copilot chat, local embeddings)" \
      org.opencontainers.image.source="https://github.com/your-org/rag-embedded-vector-assistant"

RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 rag && useradd --system --uid 10001 --gid rag --home /app rag \
    && mkdir -p /app/data/uploads && chown -R rag:rag /app

# Optional corporate/proxy root CAs (TLS interception such as Zscaler). The native Copilot runtime
# uses the OS store; the JVM uses its own cacerts, so certificates are imported into both.
COPY certs/ /tmp/extra-certs/
RUN set -e; for cert in /tmp/extra-certs/*.crt; do \
      [ -f "$cert" ] || continue; \
      cp "$cert" /usr/local/share/ca-certificates/; \
      keytool -importcert -noprompt -cacerts -storepass changeit -alias "extra-$(basename "$cert" .crt)" -file "$cert"; \
    done; \
    update-ca-certificates; rm -rf /tmp/extra-certs

WORKDIR /app
COPY --from=build --chown=rag:rag /workspace/target/extracted/dependencies/ ./
COPY --from=build --chown=rag:rag /workspace/target/extracted/spring-boot-loader/ ./
COPY --from=build --chown=rag:rag /workspace/target/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=rag:rag /workspace/target/extracted/application/ ./

USER rag
ENV PORT=8080 \
    RAG_STORAGE_PATH=/app/data/uploads \
    COPILOT_BASE_DIRECTORY=/app/data/copilot \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom"
EXPOSE 8080
VOLUME ["/app/data"]

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD curl -fsS "http://localhost:${PORT}/actuator/health/liveness" || exit 1

ENTRYPOINT ["java", "-jar", "rag-assistant.jar"]
