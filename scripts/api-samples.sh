#!/usr/bin/env bash
# Sample API calls for every endpoint. Usage: ADMIN_PASSWORD=... ./scripts/api-samples.sh
set -euo pipefail
API_URL="${API_URL:-http://localhost:8080}"
TOKEN=$(curl -fsS -X POST "$API_URL/api/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"${ADMIN_USER:-admin}\",\"password\":\"${ADMIN_PASSWORD:?set ADMIN_PASSWORD}\"}" | jq -r .accessToken)
AUTH=(-H "Authorization: Bearer $TOKEN")
JSON=(-H 'Content-Type: application/json')

echo "--- GET /actuator/health";     curl -fsS "$API_URL/actuator/health" | jq .
echo "--- GET /api/documents";       curl -fsS "${AUTH[@]}" "$API_URL/api/documents" | jq '.[] | {id, documentName, chunkCount, status}'
echo "--- POST /api/search (hybrid)"; curl -fsS "${AUTH[@]}" "${JSON[@]}" "$API_URL/api/search" \
  -d '{"query":"How many PTO days do employees get?","topK":3,"mode":"HYBRID"}' | jq '{scores, mode, top: .retrievedChunks[0].sourceDocument}'
echo "--- POST /api/chat";           curl -fsS "${AUTH[@]}" "${JSON[@]}" "$API_URL/api/chat" \
  -d '{"sessionId":"demo-123","question":"What are PTO policies?"}' | jq '{answer, citations: [.citations[] | {document, page}]}'
echo "--- POST /api/chat (follow-up uses memory)"; curl -fsS "${AUTH[@]}" "${JSON[@]}" "$API_URL/api/chat" \
  -d '{"sessionId":"demo-123","question":"Can unused days be carried over?"}' | jq '{answer, citations: [.citations[] | {document, page}]}'
echo "--- GET /api/evaluation/results"; curl -fsS "${AUTH[@]}" "$API_URL/api/evaluation/results?limit=3" | jq '.[] | {testQuestion, faithfulnessScore, relevanceScore}'
echo "--- GET /api/metrics";         curl -fsS "${AUTH[@]}" "$API_URL/api/metrics" | jq 'del(.trends)'
