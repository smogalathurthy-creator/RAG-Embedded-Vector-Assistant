# Deployment guide

## Target architecture

| Component | Azure service |
|---|---|
| Angular UI | Azure Static Web Apps (Standard) |
| Spring Boot API | Azure App Service for Linux (Web App for Containers, P0v3) with a `staging` slot |
| Secrets | Azure Key Vault (RBAC) through App Service Key Vault references and managed identity |
| Telemetry | Application Insights (workspace-based) + Log Analytics |
| Data | MongoDB Atlas (M10+ recommended for production; M0 works for demos), Vector Search + Atlas Search |
| Images | GitHub Container Registry |

## 1. Provision infrastructure

```bash
az login
export RESOURCE_GROUP=rg-rag-embedded-vector LOCATION=eastus2
export BACKEND_IMAGE=ghcr.io/<owner>/rag-embedded-vector-backend:latest
export COPILOT_GITHUB_TOKEN=<fine-grained PAT with Copilot Requests> MONGODB_URI='mongodb+srv://...' APP_ADMIN_PASSWORD='<strong-password>'
# For private GHCR images:
export REGISTRY_USERNAME=<github-user> REGISTRY_PASSWORD=<PAT with read:packages>
./scripts/deploy-azure.sh
```

Outputs: `backendUrl`, `backendAppName`, `staticWebAppUrl`, `staticWebAppName`, `appInsightsName`, `keyVaultName`.

> Key Vault references resolve after the managed identity role assignment propagates (≈ 1–5 min).
> If the first start shows unresolved references, run `az webapp restart -g $RESOURCE_GROUP -n <backendAppName>`.

## 2. Configure MongoDB Atlas network access
Add the App Service outbound IPs (`az webapp show --query outboundIpAddresses`) to the Atlas IP access list.

## 3. Configure GitHub Actions
Follow [`github-actions/README.md`](../github-actions/README.md) to set the OIDC secrets, the SWA token and the variables. Each push to `main` then:
1. Builds and tests the frontend and backend, and validates the Bicep.
2. Pushes immutable `sha-<commit>` images to GHCR.
3. Deploys the API to the **staging** slot, waits for readiness, and swaps to production.
4. Publishes the Angular build to Static Web Apps with `config.json` pointing at the API.

## 4. Manual deployment (without CI)
```bash
# API
az webapp config container set -g $RESOURCE_GROUP -n <api> --slot staging \
  --container-image-name ghcr.io/<owner>/rag-embedded-vector-backend:sha-abc1234
az webapp deployment slot swap -g $RESOURCE_GROUP -n <api> --slot staging --target-slot production
# UI
cd frontend-angular && npm ci && npm run build:prod
echo '{ "apiBaseUrl": "https://<api>.azurewebsites.net" }' > dist/rag-ui/browser/config.json
npx @azure/static-web-apps-cli deploy dist/rag-ui/browser --deployment-token <token> --env production
```

## Rollback procedures

| Scenario | Action | Time |
|---|---|---|
| Bad API release just swapped | `az webapp deployment slot swap -g <rg> -n <api> --slot staging --target-slot production` (previous version is in staging) | < 1 min |
| Older API version required | Point production at an earlier immutable tag: `az webapp config container set ... --container-image-name ...:sha-<good>` | ~2 min |
| Bad UI release | Re-run the `deploy-frontend` job of the last good workflow run, or redeploy its `frontend-dist` artifact | ~2 min |
| Bad configuration | App settings are versioned in Bicep. Re-deploy the last good commit's `infra/main.bicep` | ~3 min |
| Data issue | Atlas continuous backup: restore the cluster to a point in time. Re-ingest documents from `RAG_STORAGE_PATH` | varies |

Health endpoints used as gates: `/actuator/health/readiness` (includes MongoDB) and `/actuator/health/liveness`.

## Monitoring on Azure
- **Application Insights → Application Map / Performance**: request latency, MongoDB and GitHub Copilot calls.
- **Logs (KQL)**:
  ```kusto
  requests | where url has "/api/chat" | summarize p95=percentile(duration,95), count() by bin(timestamp, 1h)
  traces | where customDimensions.correlationId == "<id>"
  ```
- Suggested alerts: 5xx rate > 2%, p95 `/api/chat` > 15 s, readiness failures, Copilot `503` spikes.
