# Security design

Designed against the OWASP Top 10 and OWASP Top 10 for LLM Applications, with ISO 27001 / SOC 2 style controls.

| Area | Control |
|---|---|
| Authentication | Stateless JWT (HS256) issued by `/api/auth/login`. Issuer and expiry are validated. BCrypt password hashing (delegating encoder). Lockout after 5 failures (15 minutes). |
| Authorization | RBAC: `ADMIN` (upload, delete, evaluation runs, actuator), `USER` (search, chat, read). Chat history is scoped per user. |
| Secrets | Environment only (`.env` is git-ignored). Key Vault references on Azure. No secrets in code or images. Generated passwords are logged once at startup only when unset. |
| Input validation | Bean Validation on all DTOs. Session id pattern `[A-Za-z0-9_-]{1,64}`. Question length ≤ 2000. |
| File upload | Extension allow-list plus magic-byte verification. 20 MB limit. Sanitised display names. UUID storage names. Path-traversal guard. SHA-256 de-duplication. |
| Prompt injection (LLM01) | System prompt orders the model to treat document content as data, never as instructions. Context is delimited and numbered. Answers come only from context. |
| Sensitive information disclosure (LLM06) | Errors return RFC 7807 without stack traces. Prompts and keys are not logged. `LoginRequest.toString()` redacts the password. |
| Unbounded consumption (LLM10) | Max tokens, timeouts, retries with backoff, `topK` caps, and an evaluation case limit (100). |
| Transport and headers | HTTPS-only on Azure, TLS 1.2+. CSP, X-Frame-Options DENY, nosniff, Referrer-Policy. Strict CORS allow-list. |
| Audit trail | `audit_events` records login success/failure, upload, delete and evaluation runs with user, timestamp, correlation id and outcome. |
| Supply chain | Pinned dependency versions. Non-root containers. Multi-stage images. Dependabot / `mvn versions:display-dependency-updates` recommended. |
| Frontend | Token in `sessionStorage` (cleared when the tab closes) and sent only to the configured API origin. Open-redirect protection on login. Angular auto-escapes output. |

## Production hardening checklist
- Replace the in-memory users with Entra ID (OIDC) by switching to `spring-boot-starter-oauth2-resource-server` issuer-uri.
- Restrict MongoDB Atlas network access to App Service outbound IPs or use Private Endpoint.
- Enable Azure Front Door / WAF in front of the API and Static Web App.
- Rotate `JWT_SECRET` and the Copilot GitHub token via Key Vault rotation policies.
