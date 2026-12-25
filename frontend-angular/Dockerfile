# syntax=docker/dockerfile:1.7
# ---------- Build stage ----------
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY . .
RUN npm run build:prod

# ---------- Runtime stage (non-root nginx) ----------
FROM nginxinc/nginx-unprivileged:1.27-alpine
LABEL org.opencontainers.image.title="rag-embedded-vector-frontend"

# BACKEND_URL: upstream for the same-origin reverse proxy (/api, /actuator, /swagger-ui, /v3).
# API_BASE_URL: written to /config.json; leave empty to call the API through this proxy.
ENV BACKEND_URL=http://backend:8080 \
    API_BASE_URL="" \
    CLIENT_MAX_BODY_SIZE=25m

COPY docker/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --chmod=755 docker/40-runtime-config.sh /docker-entrypoint.d/40-runtime-config.sh
COPY --from=build --chown=101:101 /app/dist/rag-ui/browser /usr/share/nginx/html

USER root
RUN chown 101:101 /usr/share/nginx/html
USER 101

EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s --retries=3 CMD wget -qO- http://127.0.0.1:8080/healthz || exit 1
