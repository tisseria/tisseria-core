# TISSERIA IAM — contexte utilisateur (access token)

Socle aligné sur **tisseria-security-catalog** : Kotlin, hexagonal strict,
OpenAPI (delegate), FluentCaseTest (`*UseCaseUT` / `*UseCaseIT`), Maven,
Spring Boot 4.2.

Endpoint :

```text
GET /api/v1/auth/me
```

Réponse : claims Cognito mappés (`userId`/sub, `preferredUsername`, `email`, `username`) + `productCode` (résolu via `client_id`).
Tenant, rôles, permissions, M2M, Mongo, AccessContext : hors périmètre.

## Stack

| Élément | Valeur |
|---------|--------|
| Langage | Kotlin 2.3 |
| JVM cible | 21 (compile local) — specs projet : **Java 25** |
| Spring Boot | 4.2.0 |
| Contrat | `src/main/resources/openapi.yaml` |
| Tests manuels | `http/auth.http` + `http/http-client.env.json` |

## Run local

Configuration centralisée sous `tisseria.iam.cognito` (voir `docs/Tisseria-Cognito-Java-v1.0/examples/application.yml`).

Le `application.yml` de base ne contient **aucune** clé Cognito. Ce dépôt ne porte **pas** la config déployée (staging/prod) : livrée par la plateforme (ConfigMap, Spring Cloud Config, etc.).

**Local** — profil `local` uniquement (`application-local.yml`) :

```bash
export TISSERIA_HUMAN_CLIENT_SECRET='...'
export TISSERIA_MACHINE_CLIENT_SECRET='...'
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

### N clients humains (multi-produit, même User Pool)

```yaml
tisseria:
  iam:
    cognito:
      issuer-uri: https://cognito-idp.<region>.amazonaws.com/<pool-id>
      human-clients:
        <client-id-tisseria>: tisseria
        <client-id-escalia>: escalia
```

Le claim JWT `client_id` est résolu en `productCode` via `HumanClientProductRegistrySpi` (config aujourd’hui, Mongo à product-registration).

| Clé YAML | Rôle |
|----------|------|
| `issuer-uri` | User Pool Cognito |
| `human-clients` | N app clients humains → `productCode` |
| `machine-clients` | Réservé M2M (futur) |

Décoder JWT : `token_use=access` + `client_id` doit figurer dans `human-clients` si la map n’est pas vide.

Port par défaut : **8081**.

## Cross-product grants

The gateway exposes the [grant contract](../tisseria-docs/public/openapi/access.yaml) under `/access/`.
Use the authenticated caller's own product host, even when administering or checking access to another product.
Keys use the source product, Cognito `sub` (not membership ID), and target product.

- `{ "productGlobal": true, "tenantIds": [] }` applies to current and future tenants.
- `{ "productGlobal": false, "tenantIds": ["tenant-a"] }` applies only to the listed tenants.
- `{ "productGlobal": false, "tenantIds": [] }` revokes the grant. `PUT` replaces the whole selection.

Tenant administrators need `cross-product-tenant-grants-manage` in every affected target tenant, including tenants removed by the replacement. Global administration is disabled unless `tisseria.iam.product-grants.platform-authority-tenant` names a Tisseria tenant; the caller must have `cross-product-global-grants-manage` there. MongoDB (`tisseria.iam.mongodb.uri`) is required for grant storage.

The self decision endpoint checks the grant synchronously. Omitting `tenantId` checks only for a product-global grant. The decision does not issue a token, grant permissions, create a membership, or change the gateway's product-host boundary.

## Tests

```bash
mvn verify
```

- UT : `AuthenticationContextUseCaseUT` — 2 scénarios domaine (AUTH-01, AUTH-03)
- IT : `AuthenticationContextUseCaseIT` — mêmes scénarios en HTTP
- IT transport : `AuthenticationContextTransportUseCaseIT` — AUTH-401 (filtre Spring, sans UT)

Alignement FluentCaseTest : `references/layout.md`, `scenario-style.md`, `fixtures-and-assertions.md`, `integration-stack.md` du skill `tisseria-fluent-case-test`.