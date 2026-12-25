#!/usr/bin/env bash
# Logs in, uploads the sample policy documents and runs the evaluation suite.
# Usage: API_URL=http://localhost:8080 ADMIN_USER=admin ADMIN_PASSWORD=... ./scripts/seed-sample-docs.sh
set -euo pipefail
cd "$(dirname "$0")/.."
[[ -f .env ]] && { set -a; source .env; set +a; }

API_URL="${API_URL:-http://localhost:${BACKEND_PORT:-8080}}"
ADMIN_USER="${ADMIN_USER:-${APP_ADMIN_USERNAME:-admin}}"
ADMIN_PASSWORD="${ADMIN_PASSWORD:-${APP_ADMIN_PASSWORD:-}}"
[[ -z "$ADMIN_PASSWORD" ]] && { echo "Set ADMIN_PASSWORD (or APP_ADMIN_PASSWORD in .env)"; exit 1; }

command -v jq >/dev/null || { echo "jq is required"; exit 1; }

TOKEN=$(curl -fsS -X POST "$API_URL/api/auth/login" -H 'Content-Type: application/json' \
  -d "$(jq -n --arg u "$ADMIN_USER" --arg p "$ADMIN_PASSWORD" '{username:$u,password:$p}')" | jq -r .accessToken)
echo "Authenticated as $ADMIN_USER"

for f in docs/sample-data/*.txt; do
  code=$(curl -s -o /tmp/upload.json -w '%{http_code}' -X POST "$API_URL/api/documents/upload" \
    -H "Authorization: Bearer $TOKEN" -F "file=@$f")
  case "$code" in
    201) echo "Uploaded $(basename "$f"): $(jq -r '"\(.chunkCount) chunks, status \(.status)"' /tmp/upload.json)" ;;
    409) echo "Skipped $(basename "$f") (already uploaded)" ;;
    *)   echo "Failed $(basename "$f") [$code]: $(cat /tmp/upload.json)"; exit 1 ;;
  esac
done
rm -f /tmp/upload.json

echo "Running evaluation (heuristic metrics)..."
curl -fsS -X POST "$API_URL/api/evaluation/run" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"useLlmJudge": false}' | jq '{runId, totalCases, avgFaithfulness, avgRelevance, avgContextPrecision, avgContextRecall, overallScore}'
