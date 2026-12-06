# TISSERIA Backoffice

Minimal Vite + TypeScript SPA aligned with **tisseria-iam-service** human authentication (opaque challenges, password recovery, voluntary TOTP, compromise).

## Local setup

1. Copy `.env.example` to `.env.local`.
2. IAM on **8081** (`tisseria-iam-service`, profile `local`) and **API gateway** on **8888**
   (`tisseria-api-gateway`, profile `local`). Ajouter `127.0.0.1 api.tisseria.com` dans
   `/etc/hosts`. Configurer `VITE_GATEWAY_BASE_URL=http://api.tisseria.com:8888` dans `.env.local`.
   Côté IAM (obligatoire pour login, sinon `UNKNOWN_PRODUCT: tisseria`) :
   `export TISSERIA_COGNITO_TISSERIA_HUMAN_CLIENT_SECRET=…` avant `mvn spring-boot:run -Dspring-boot.run.profiles=local`.
3. Start the app:

```bash
npm install
npm run dev
```

Open `http://localhost:5173/`. The shell is the Console V1.0 (Terracotta Weave). Sidebar: sign-in, password recovery, session overview, effective access, machine token, security, settings.

After sign-in, the dashboard decodes the Cognito token locally for display, then calls
`GET /access/context/me/{tenantId}` once via the gateway (`VITE_DEFAULT_TENANT_ID`, default
`local`) and lists **effective permissions** from IAM. The browser does not call `/me`.

### H2M flows

| Route | Purpose |
| --- | --- |
| `/` | `POST /auth/login` (gateway → IAM) — `AUTHENTICATED` / `CHALLENGE_REQUIRED` |
| (in-flow) | `POST /auth/login/challenges/{challengeId}/respond` |
| `/forgot` | `POST /auth/password/forgot` |
| `/reset` | `POST /auth/password/confirm` |
| `/dashboard` | Local Cognito claims, `GET /access/context/me/{tenantId}`, optional MFA TOTP, `POST /auth/security/compromise` |

The browser never sees Cognito client secrets or provider sessions. Only opaque `challenge.id` values are reused.

Challenge types supported in the UI: `PASSWORD_CHANGE_REQUIRED` (including `reason=SECURITY_COMPROMISE`), `TOTP_MFA_REQUIRED`, `MFA_SETUP_REQUIRED`, `MFA_SELECTION_REQUIRED` (TOTP only; SMS is policy-blocked server-side).

Errors display IAM `AUTHENTICATION_FAILED` messages and codes when present.

### M2M

**Get machine token** calls `POST /auth/m2m/token` then `GET /auth/m2m/context` via the gateway
(secret M2M reste côté IAM).

See also `tisseria-iam-service/docs/authentication-frontend-scenarios.md`.