---
name: tisseria-console
description: Build and refactor Tisseria Backoffice administration screens (App Shell, navigation, identities, roles, access, catalog, security) with the right business concepts, permission gating and sensitive-data rules. Use for any screen, route, navigation or IAM interaction in tisseria-backoffice.
---

Apply `tisseria-ui` first.

# Architecture
- `app/layout.tsx` renders `Provider` (theme, language) and `ConsoleApp`; the catch-all `app/[[...slug]]/page.tsx` returns null. Routing is client-side (`usePathname`, `next/link`) in `src/screens/routes.tsx`.
- `src/components/console-app.tsx`: session state (boot, signed-out, signed-in). `src/components/app-shell.tsx`: masthead, context switcher, sidebar. `src/console/context.tsx`: user, tenant, effective access, `can()`, `switchTenant`, `failure()`.
- `src/iam/client.ts` is the only gateway client. Do not call IAM from elsewhere; do not change endpoints or payloads without an OpenAPI change in tisseria-iam-service.

# App Shell (navigation must never disappear)
- `/` presents the platform; `/iam` presents the IAM overview. Keep existing IAM deep links working. Declare service metadata and route ownership in `src/components/services.tsx`. Keep unavailable services explicitly labelled and non-interactive.
- Never return `null` while booting or loading access. `BootShell` renders the same grid as the shell, server-side, so the first paint already has masthead and sidebar.
- `preferenceBootScript` (inline in `<head>`) applies theme, `lang`, `data-sidebar` and `data-session` before paint. Any new pre-paint preference goes there.
- Loading, errors and restrictions replace the content area only. Masthead and sidebar stay mounted across navigation.
- Desktop (>=1024px): persistent sidebar, collapsible to 64px, persisted in `tisseria-sidebar`. Below: drawer with overlay, closes on route change and Escape.
- Navigation entries live in the `navigation` array; one entry per business area, `aria-current="page"` on the active one.

# Business concepts (never mix them)
- Product: fixed by the session (gateway host and token). Discover registered codes via Security Catalog `GET /api/v1/products`; registration is not authorization. Do not reuse the active product token for another product. A product switch requires a backend contract for authorized product discovery and establishing a product-scoped session.
- Client (tenant): switchable, validated with `GET /access/context/me/{tenant}` before switching. Unknown or denied clients show an inline error and keep the current client.
- Global identity (Cognito `sub`, `externalId` in the contract) is distinct from its membership (attachment to a client for a product: `membershipId`, roles, state, origin) and from effective access (roles after subscription restrictions).
- Roles grant permissions from the Security Catalog. Show assigned permissions and effective access separately. Never assume role inheritance.
- Do not invent concepts, fields or data. If the API does not provide something (email of a member, dates, effective access of another member), say so and list it as a backend need.

# Permission gating
- Codes are in `src/console/permissions.ts`. Use `can(code)`; the backend stays the authority.
- Without a permission: keep the action visible but disabled with the missing code (`deniedHint`), or show `Restricted` for a whole page. Labels follow rights ("Voir" vs "Gérer").
- Destructive actions use `ConfirmDialog`; failures stay in the dialog and raise a toast. `SessionExpiredError` signs out with a notice.

# Sensitive data (enforced in code, not CSS)
- Never render, log or store: raw access, refresh or ID tokens, JWT payloads, secrets, credentials, provider sessions, challenge identifiers.
- `pickLoginFields` drops the refresh token from the login response. Only `access_token` is kept, in sessionStorage. Sign-out clears it and the client choice.
- The TOTP setup key is shown only during setup, with a warning.
- No local JWT decoding for display. User info comes from `GET /auth/me`.

# Information relevance
- Every element must help a decision or action. Prefer names over codes; show codes in mono as secondary text only where admins need them (permission codes, identifiers).
- Translate states and origins (`format.ts`). No raw enums in the UI.
- Each page: breadcrumb, title, one-line lead, Guides menu with existing docs only (`src/console/docs.ts`). Missing docs are listed in `docs/ui-refactor.md`, never linked to invented URLs.

# Identity screens pattern (reference for future list/detail screens)
- List: toolbar (add, search, status segmented control with counts, role filter), sortable columns, row menu, pagination, skeleton, empty and no-result states.
- Detail: tabs Overview / Roles and permissions, facts grid, assigned roles, read-only permission tree, danger zone last.
- Create/edit: labelled fields with help, sticky summary aside, primary action disabled until valid.

# UX maturity checklist
- Shell persistent on refresh and navigation; FR/EN and both themes complete.
- Loading, empty, error, restricted and read-only states designed for each screen.
- Keyboard: all actions reachable, Escape closes overlays, focus visible.
- No horizontal overflow at 390px; tables scroll inside their container.
- No sensitive data in DOM, storage (beyond the access token) or screenshots.
- Docs links resolve; backend gaps documented.
