#!/usr/bin/env bash
# One-command local startup: validates .env, then starts MongoDB Atlas Local, backend and frontend.
set -euo pipefail
cd "$(dirname "$0")/.."

if [[ ! -f .env ]]; then
  cp .env.example .env
  echo "Created .env from .env.example - set COPILOT_GITHUB_TOKEN (and optionally passwords), then re-run."
  exit 1
fi

# shellcheck disable=SC1091
set -a; source .env; set +a
if [[ -z "${COPILOT_GITHUB_TOKEN:-}" ]]; then
  echo "WARNING: COPILOT_GITHUB_TOKEN is empty - the app will start but chat will return 503."
  echo "         Set it with: COPILOT_GITHUB_TOKEN=\$(gh auth token)  (or a fine-grained PAT with Copilot Requests)."
fi
if [[ -z "${JWT_SECRET:-}" ]]; then
  echo "INFO: JWT_SECRET empty - a random key is generated per start (tokens invalidated on restart)."
fi

docker compose up --build -d
echo "Waiting for backend health..."
for _ in $(seq 1 60); do
  if curl -fsS "http://localhost:${BACKEND_PORT:-8080}/actuator/health" >/dev/null 2>&1; then
    echo "Backend UP"
    break
  fi
  sleep 5
done

cat <<MSG

  Frontend : http://localhost:${FRONTEND_PORT:-4200}
  Swagger  : http://localhost:${BACKEND_PORT:-8080}/swagger-ui.html
  Health   : http://localhost:${BACKEND_PORT:-8080}/actuator/health

  Admin user: ${APP_ADMIN_USERNAME:-admin}  (if APP_ADMIN_PASSWORD is empty, see: docker compose logs backend | grep -i password)
  Seed demo data: ./scripts/seed-sample-docs.sh
MSG
