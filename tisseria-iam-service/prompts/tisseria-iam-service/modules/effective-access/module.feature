## Description

Le module **effective-access** matérialise l’**autorisation IAM** telle que les produits consommateurs l’utilisent : calcul du **contexte d’accès** (permissions effectives), définition du **contrat cache** côté consommateur, **invalidation** fiable via outbox + Kafka, et **observabilité** / sécurité des appels.

C’est le point de convergence de `product-identity`, `tenant-access` et `subscription-entitlement`.

## Ordre de travail

1. `01-access-context.feature` — après membership, rôles, entitlements
2. `02-cache-contract.feature` — après 01-access-context.feature
3. `03-access-invalidation-outbox.feature` — après mutations amont (souvent en parallèle)
4. `04-security-observability.feature` — transversal, en dernier dans le module

Travailler **`module.feature` d’abord**, puis les fichiers dans cet ordre.

## Specs

| Spec | Rôle |
|------|------|
| `access-context` | Diagnostic et API de résolution (attribuées / effectives / restreintes) |
| `cache-contract` | Règles TTL, clés, dégradation — contrat consommateur |
| `access-invalidation-outbox` | Transaction outbox + publication Kafka |
| `security-observability` | AuthZ des appels, métriques, frontière Audit future |


## Principe CDC ACL-04 / simulateur

Permission **effective** ⇔ présente dans les rôles assignés **ET** (non commerciale **OU** feature commerciale active) **ET** contrôles sécurité (session, suspension, etc.).

## Références

DCT §03–05, CDC §08, CACHE-*, OBS-03.

## Stack

| Élément | Valeur |
|---------|--------|
| Langage | **Java 25** (LTS) |
| Framework | **Spring Boot 4.2** (BOM 4.2.x) |
| Build | **Maven** |
| Forme | Hexagone dans le monolithe IAM |

**Interdit :** Kotlin, Gradle, multi-runtime.
