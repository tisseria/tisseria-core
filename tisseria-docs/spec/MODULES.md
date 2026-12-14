# Modules

Un module est le seul point d'extension du portail. L'ajouter ne modifie pas le shell, la recherche ni la génération de `llms.txt`.

## Manifeste

Fichier `modules/<id>/module.yaml`.

```yaml
id: catalog
title: Security Catalog
status: stable                 # draft | stable
audience: [backend]            # human | machine | backend
products: [tisseria, escalia]  # hosts qui exposent ce module
contract:
  source: sibling              # sibling tant que le monorepo est la source ; git ensuite
  path: ../tisseria-security-catalog/src/main/resources/openapi.yaml
  version: 1.0.0               # info.version du fichier source
  checksum: null               # sha256 de la copie contracts/vendor, posé par la PR de vendor
facade:
  mode: host-rewrite           # prefix | host-rewrite | identity
  public: /v1/products/permissions
  upstream: /api/v1/products/{productCode}/permissions
  productFrom: host
visibility:
  includeTags: [ProductCatalog]
  excludePathPrefixes: [/internal/]
  excludeTags: [GatewayInternal]
guides: [overview, integration]
fixtures: fixtures/catalog     # absent si pas de playground
playground: false
```

`facade.mode` :

| Mode | Usage |
| --- | --- |
| `prefix` | La gateway réécrit un préfixe. `publicPrefix` et `upstreamPrefix` sont obligatoires. |
| `host-rewrite` | Le chemin public diffère, et un paramètre vient du host. |
| `identity` | La gateway transfère le chemin tel quel. Défaut d'un futur service exposé sous `/api/**`. |

`guides` liste des pages MDX dans `content/modules/<id>/`. Le minimum est `overview` et `integration`. La référence Scalar est générée ; elle ne se rédige pas à la main.

`status: draft` enregistre le module sans le proposer comme surface stable. `playground: false` est le défaut.

## Modules enregistrés

| id | Source | Façade | Tags publiés |
| --- | --- | --- | --- |
| `identity` | `tisseria-iam-service` OpenAPI `0.1.0` | `/auth` → `/api/v1/auth` | `Authentication`, `MachineAuthentication` |
| `access` | même fichier | `/access` → `/api/v1/access` | `EffectiveAccess` |
| `catalog` | `tisseria-security-catalog` OpenAPI `1.0.0` | `GET /v1/products/permissions` → `GET /api/v1/products/{productCode}/permissions` | `ProductCatalog` |

Les manifestes concrets sont dans `modules/identity`, `modules/access` et `modules/catalog`.

Chemins publics identité : `POST /auth/login`, `POST /auth/login/challenges/{challengeId}/respond`, `POST /auth/password/forgot`, `POST /auth/password/confirm`, `POST /auth/mfa/totp/enroll`, `POST /auth/mfa/totp/verify`, `POST /auth/security/compromise`, `POST /auth/m2m/token`, `GET /auth/m2m/context`, `GET /auth/me`.

Chemins publics accès : `GET /access/context/me/{tenantId}`, `GET /access/context/users/{userId}/{tenantId}`.

Le tag `GatewayInternal` (`GET /internal/v1/clients`, `GET /internal/v1/identities/resolve`) est exclu des trois modules.

## Ajouter un module

1. Déposer `modules/<id>/module.yaml`, puis `content/modules/<id>/overview.mdx` et `integration.mdx`.
2. Donner à chaque opération du contrat source une visibilité. Le build échoue si une opération n'est ni incluse ni exclue.
3. Écrire les exemples sur le host gateway (`http://api.tisseria.com:8888` en local), pas sur le port du service.
4. Protéger le service avec `tisseria-iam-lib`. Déclarer les permissions dans le catalogue quand l'autorisation du module existe.
5. Ajouter un host gateway seulement pour un nouveau produit. Ajouter une route dédiée seulement si le chemin public n'est pas déjà couvert par `/api/**`.
6. Laisser `playground: false` tant qu'il n'y a pas de fixtures validées contre le contrat consommateur.
7. Passer `status` de `draft` à `stable` quand les exemples correspondent à la projection.

Produits ayant un host aujourd'hui : `tisseria`, `escalia`. Un nouveau `product_id` dans le JWT ne crée pas une page de doc tant que la gateway ne route pas son host.

## Routes produit et client implicite

Les backends produit exposent `/api/v1/**` **sans** `{tenantId}` dans le chemin (ex. `/api/v1/collaborators`, `/api/v1/leases`). Le BFF pose `X-Tisseria-Tenant-Id` ; la passerelle vérifie le siège, charge le contexte avant signature, et signe `tenant_id` et `user_id` dans le JWT interne. Les routes IAM publiques restent `/tenants/{tenantId}/…` ; sur ce préfixe la passerelle lit le client dans l'URL.

Documentation : [Jetons](/docs/iam/backend/tokens), [Intégration Spring](/docs/products/spring).
