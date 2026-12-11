# TISSERIA Backoffice

Next.js 15 administration console for Tisseria products: identities and memberships, roles, effective access, Security Catalog and account security. It talks only to **tisseria-api-gateway**, never directly to IAM.

## Local setup

1. Copy `.env.example` to `.env.local`.
2. IAM on **8081** (`tisseria-iam-service`, profile `local`) and **API gateway** on **8888**
   (`tisseria-api-gateway`, profile `local`). Add `127.0.0.1 api.tisseria.com` to `/etc/hosts`
   and set `NEXT_PUBLIC_GATEWAY_BASE_URL=http://api.tisseria.com:8888`.
   IAM needs `TISSERIA_HUMAN_CLIENT_SECRET` (otherwise `UNKNOWN_PRODUCT: tisseria`).
3. Optional: run `tisseria-docs` on port 3000 for the Guides links (`NEXT_PUBLIC_DOCS_BASE_URL`).
4. Start the console:

```bash
npm install
npm run dev
```

Open `http://localhost:3201/`.

## What the console calls

| Area | Gateway calls |
| --- | --- |
| Sign-in, challenges, recovery | `POST /auth/login`, `POST /auth/login/challenges/{id}/respond`, `POST /auth/password/forgot`, `POST /auth/password/confirm` |
| Session | `GET /auth/me`, `POST /auth/logout` |
| Client context and effective access | `GET /access/context/me/{tenantId}` |
| Identities (memberships) | `/tenants/{tenantId}/memberships/**` |
| Roles | `/tenants/{tenantId}/roles/**` |
| Security Catalog | `GET /api/v1/products/{code}/permissions` (fallback `/v1/products/permissions`) |
| Account security | `POST /auth/mfa/totp/enroll`, `POST /auth/mfa/totp/verify`, `POST /auth/security/compromise` |

Challenge types handled: `PASSWORD_CHANGE_REQUIRED` (including `reason=SECURITY_COMPROMISE`), `TOTP_MFA_REQUIRED`, `MFA_SETUP_REQUIRED`, `MFA_SELECTION_REQUIRED` (TOTP only).

## Security
- Only the access token is kept, in `sessionStorage`. The refresh token returned at login is discarded; tokens are never decoded or displayed.
- Challenge identifiers, secrets and provider sessions are never rendered. The TOTP setup key is shown only during setup.
- Actions are gated with the effective permissions from IAM; IAM remains the authority.

## Documentation
- Design and screen conventions: `.cursor/skills/tisseria-ui`, `.cursor/skills/tisseria-console`.
- Overhaul decisions, acceptance results, backend needs and missing guides: `docs/ui-refactor.md`.
- Visual acceptance with synthetic data: `docs/recette/mock-gateway.js` (never imported by the app).
- Authentication scenarios: `tisseria-iam-service/docs/authentication-frontend-scenarios.md`.
