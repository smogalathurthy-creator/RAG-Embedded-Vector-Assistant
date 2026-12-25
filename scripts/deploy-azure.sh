#!/usr/bin/env bash
# Provisions Azure infrastructure with Bicep. Secrets are read from the environment (never from files in git).
# Usage: RESOURCE_GROUP=rg-rag-embedded-vector LOCATION=eastus2 BACKEND_IMAGE=ghcr.io/org/rag-embedded-vector-backend:latest \
#        COPILOT_GITHUB_TOKEN=... MONGODB_URI=... APP_ADMIN_PASSWORD=... ./scripts/deploy-azure.sh
set -euo pipefail
cd "$(dirname "$0")/.."
: "${RESOURCE_GROUP:?}" "${LOCATION:?}" "${BACKEND_IMAGE:?}" "${COPILOT_GITHUB_TOKEN:?}" "${MONGODB_URI:?}" "${APP_ADMIN_PASSWORD:?}"
JWT_SECRET="${JWT_SECRET:-$(openssl rand -base64 48)}"

az group create -n "$RESOURCE_GROUP" -l "$LOCATION" -o none
az deployment group create -g "$RESOURCE_GROUP" -n "rag-$(date +%Y%m%d%H%M%S)" \
  -f infra/main.bicep -p infra/main.parameters.json \
  -p backendImage="$BACKEND_IMAGE" copilotGithubToken="$COPILOT_GITHUB_TOKEN" copilotModel="${COPILOT_MODEL:-}" mongodbUri="$MONGODB_URI" \
     jwtSecret="$JWT_SECRET" adminPassword="$APP_ADMIN_PASSWORD" userPassword="${APP_USER_PASSWORD:-}" \
     registryUsername="${REGISTRY_USERNAME:-}" registryPassword="${REGISTRY_PASSWORD:-}" \
  --query properties.outputs -o json
