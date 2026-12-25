# GitHub Actions – CI/CD

The pipeline lives in [`.github/workflows/ci-cd.yml`](../.github/workflows/ci-cd.yml) (GitHub only executes workflows from that path).

```mermaid
flowchart LR
  A[frontend: npm ci → test → build] --> D[docker: build & push GHCR]
  B[backend: mvn verify] --> D
  C[infra-lint: az bicep build] --> D
  D --> E[deploy-backend: staging slot → health gate → swap]
  E --> F[deploy-frontend: Static Web Apps]
```

| Trigger | Jobs executed |
|---|---|
| Pull request to `main` | frontend, backend, infra-lint, docker (build only, no push) |
| Push to `main` | All jobs including push to GHCR and Azure deployment |
| `workflow_dispatch` | Same as push |

## Required configuration

Create a GitHub **environment** named `production` (add required reviewers for an approval gate).

### Secrets
| Name | Description |
|---|---|
| `AZURE_CLIENT_ID` | App registration / user-assigned identity client ID with federated credential for this repo |
| `AZURE_TENANT_ID` | Entra ID tenant ID |
| `AZURE_SUBSCRIPTION_ID` | Target subscription |
| `AZURE_STATIC_WEB_APPS_API_TOKEN` | `az staticwebapp secrets list -n <swa> --query properties.apiKey -o tsv` |

### Variables
| Name | Example |
|---|---|
| `AZURE_WEBAPP_NAME` | `ragassist-api-abc123` (Bicep output `backendAppName`) |
| `AZURE_RESOURCE_GROUP` | `rg-rag-embedded-vector` |

## OIDC (passwordless) setup

```bash
APP_ID=$(az ad app create --display-name gh-rag-embedded-vector --query appId -o tsv)
az ad sp create --id $APP_ID
az ad app federated-credential create --id $APP_ID --parameters '{
  "name": "gh-main", "issuer": "https://token.actions.githubusercontent.com",
  "subject": "repo:<org>/<repo>:environment:production", "audiences": ["api://AzureADTokenExchange"] }'
az role assignment create --assignee $APP_ID --role "Website Contributor" \
  --scope /subscriptions/<sub>/resourceGroups/rg-rag-embedded-vector
```

## Rollback

The backend deploys to the `staging` slot first; production is only swapped after `/actuator/health/readiness` is `UP`.
To roll back after a swap, swap again (the previous version is now in `staging`):

```bash
az webapp deployment slot swap -g rg-rag-embedded-vector -n <app> --slot staging --target-slot production
```

Or redeploy a known-good immutable tag: `ghcr.io/<owner>/rag-embedded-vector-backend:sha-<commit>`.
