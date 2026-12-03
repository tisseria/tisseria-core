# Ordre de matérialisation — tisseria-iam-service

Pipeline par unité : **`*.feature`** → `yadra formalize` / `yadra make` → `yadra validate` → `yadra seal`.

**Préséance sources (v1.0) :** CDC v1.0 > Annexe Cognito v1.0 > DCT (infra) > zip Java (illustration) > CDC v0.6 / simulateur (non normatifs).

**Dépendances inter-repo (hors KSL) :**

1. Avant `catalog-import` : Security Catalog (`catalog-format` + `catalog-publication`).
2. Consommateurs M2M : repo **`tisseria-iam-lib`** (JAR) — formalizable en parallèle après contrat `machine-authentication`.

---

## Double ordre — T1 vs T2

| Piste | Règle |
|-------|--------|
| **T1** | Formalize par phases ; ports hexagonaux peuvent référencer specs aval |
| **T2** | Runtime : membership (+ rôle/abonnement pour REG) avant auth user complète ; AccessContext après entitlements |

**`authentication-context`** consomme membership (`tenant-access`) : **T2 membership avant T2 auth**.

**`provisioning` (REG v1.0)** orchestre user + tenant + membership + rôle initial + abonnement via **ports** vers `tenant-access` / `subscription-entitlement` — T2 provisioning **après** (ou avec) les ports membership/plan disponibles, sinon stub ports scellés.

### Ordre T2 recommandé

| Tranche | Specs | Note |
|---------|-------|------|
| V0 | phase 0 + 4 modules | |
| V1 | `bootstrap` → `product-registration` → `catalog-import` → `machine-authentication` | Client ID + M2M serveur |
| V2 | `roles-governance` + `plan-versioning` (minimum) | Rôle / offre initiaux |
| V3 | `customer-membership` (+ ports subscription) | |
| V4 | `provisioning` | REG atomique via ports ; scope M2M |
| V5 | `authentication-context` → `session-lifecycle` | JWT Cognito only |
| V6 | reste subscription + `access-context` → cache → outbox → observabilité | |

Repo **`tisseria-iam-lib`** : T1/T2 après V1 (contrat scopes + URL IAM connus).

---

## Phase 0 — Racine IAM

| # | Fichier | Sortie KSL |
|---|---------|------------|
| 0.1 | `prompts/platform-root.feature` | `ksl/root.project.ksl` |
| 0.2 | `prompts/tisseria-iam-service.feature` | `…/tisseria-iam-service.project.ksl` |

Puis les quatre `modules/<module>/module.feature`.

---

## Phase 1 — Module `product-identity`

| Ordre | Spec | Dépendances | Notes |
|-------|------|-------------|--------|
| 1 | `bootstrap` | phase 0 | |
| 2 | `product-registration` | bootstrap | Pool / env ; clients humain+machine |
| 3 | `catalog-import` | Security Catalog | |
| 4 | `machine-authentication` | product-registration | Validation JWT machine + scopes |
| 5 | `provisioning` | registration, M2M, ports membership/plan | REG-01–03 |
| 6 | `authentication-context` | provisioning ; port membership | **Pas** de JWT IAM ; **T2 après** membership |
| 7 | `session-lifecycle` | authentication-context | Cognito vérité sessions ; pas Mongo sessions |

---

## Phase 2 — Module `tenant-access`

| Ordre | Spec | Dépendances |
|-------|------|-------------|
| 8 | `customer-membership` | provisioning (réciproque ports) |
| 9 | `roles-governance` | catalog-import |
| 10 | `invitations-seat-quota` | membership, entitlement-resolution |
| 11 | `custom-roles` | roles-governance |

---

## Phase 3 — Module `subscription-entitlement`

| Ordre | Spec | Dépendances |
|-------|------|-------------|
| 12 | `plan-versioning` | catalog-import |
| 13 | `subscription-lifecycle` | plan-versioning, customer-membership |
| 14 | `trials-options` | subscription-lifecycle |
| 15 | `entitlement-resolution` | subscription-lifecycle, trials-options |
| 16 | `expiry-watcher` | entitlement-resolution, outbox |

---

## Phase 4 — Module `effective-access`

| Ordre | Spec | Dépendances |
|-------|------|-------------|
| 17 | `access-context` | membership, rôles, entitlements ; JWT Cognito user |
| 18 | `cache-contract` | access-context |
| 19 | `access-invalidation-outbox` | mutations amont |
| 20 | `security-observability` | transversal |

---

## Graphe simplifié

```mermaid
flowchart LR
  subgraph ext [Repos ]
    CF[catalog-format]
    CP[catalog-publication]
    LIB[tisseria-iam-lib]
    CF --> CP
  end
  subgraph pi [product-identity]
    BS[bootstrap]
    PR[product-registration]
    CI[catalog-import]
    M2M[machine-authentication]
    PV[provisioning]
    AC[authentication-context]
    SL[session-lifecycle]
    BS --> PR --> CI
    PR --> M2M
    M2M --> PV
    AC --> SL
  end
  CP -->|REST| CI
  LIB -.->|client_credentials| M2M
  CI --> RG[roles-governance]
  CI --> PL[plan-versioning]
  subgraph ta [tenant-access]
    CM[customer-membership]
    RG
  end
  PV --> CM
  CM --> AC
  PL --> SUB[subscription-lifecycle]
  CM --> SUB
  subgraph ea [effective-access]
    CTX[access-context]
    CACHE[cache-contract]
    OB[access-invalidation-outbox]
    CTX --> CACHE --> OB
  end
  AC --> CTX
  ENT[entitlement-resolution] --> CTX
  SUB --> ENT
```

---

## Hors périmètre prompts IAM (cette mission)

- Frontend console, Gateway, Terraform / `tisseria-tf`.
- Service Audit complet ; challenges MFA détaillés.
- Transformer `tisseria-iam-lib` en microservice.
- SDK métier d’autorisation (hors JAR M2M).

---

## Checklist « prêt au formalize »

- [ ] `module.feature` lu, puis les `NN-<spec>.feature` dans l’ordre du module
- [ ] Scénarios structurés si impact v1.0
- [ ] Strategies : Hexagonal ; Validator / FluentCaseTest si API
- [ ] Cognito = seul JWT ; pas de session Mongo métier
- [ ] Points « à clarifier » listés
