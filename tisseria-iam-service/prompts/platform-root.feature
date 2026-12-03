## Description

Ce document fixe l’intention du dépôt **tisseria-iam-service** pour Yadra : matérialiser le **backend mutualisé** Identity & Access (produits, clients/tenants, memberships, rôles, forfaits et abonnements, droits commerciaux, **AccessContext** REST, invalidation cache). Ce repository **n’héberge pas** le Security Catalog (`tisseria-security-catalog`), ni **`tisseria-iam-lib`** (repo Maven séparé), ni le frontend console Tisseria.

**Yadral / Yadra** est une collaboration technologique distincte : ce dépôt suit le **CDC v1.0** et l’**annexe Cognito v1.0**, pas les modules produits Yadral.

## Préséance documentaire

| Priorité | Document | Rôle |
|----------|----------|------|
| 1 | `docs/Tisseria-IAM-Cahier-des-charges-v1.0.pdf` | Métier et recette |
| 2 | `docs/Tisseria-IAM-Annexe-Cognito-v1.0-scenarios.pdf` | Auth, M2M, cache, sessions |
| 3 | `docs/tisseria-iam-conception-technique-v1.0.pdf` | Stack infra |
| 4 | `docs/Tisseria-Cognito-Java-v1.0.zip` | Illustration uniquement |
| — | CDC v0.6, simulateur | Non normatifs |

## Stack scellée (runtime)

| Élément | Valeur |
|---------|--------|
| Langage | **Java 25** (LTS) |
| Framework | **Spring Boot 4.2** (BOM 4.2.x au moment du build) |
| Build | **Maven** |
| Forme | Monolithe modulaire hexagonal |

**Interdit :** Kotlin, Gradle, multi-runtime. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.


## Stack plateforme (infra)

- **Cognito** : unique émetteur JWT (humain + machine) ; **IAM** : autorisations et AccessContext — **aucun JWT propriétaire Tisseria**.
- **Un User Pool par environnement** ; App Clients distincts humain / machine ; produit via **Client ID** enregistré.
- MongoDB RS + transactions ; outbox `AccessContextInvalidated` ; **pas** de collection métier de sessions Cognito.
- Redis privé IAM (optionnel) ; Kafka (invalidation seulement) ; Vault.
- Consommateurs : cache local des droits + JAR **`tisseria-iam-lib`** pour M2M (hors ce repo).

## Multitenancy et frontières

- Isolation logique **produit** + **tenant (client)** sur les données IAM.
- Les produits appellent des **API REST** ; aucun accès direct à la base ou au cache IAM.
- Autorisation **ressources métier** chez le produit ; IAM fournit AccessContext (permissions effectives ∩ droits commerciaux ∩ rôles).

## Intégrations externes (ports)

| Système | Rôle IAM |
|---------|----------|
| Amazon Cognito | Identité, JWT, sessions auth, Client Credentials M2M |
| Security Catalog | Source permissions via import REST |
| HashiCorp Vault | Secrets (Client Secret, Kafka, Mongo…) |
| Kafka | `AccessContextInvalidated` uniquement |
| Service Audit (futur) | Consultation — **ne pas implémenter** ici |

## Layout cible

- `src/` — `PROJECT_HOME` (`repo.path` à la racine du dépôt)
- `prompts/` — Doc First
- `docs/` — sources scellées, runbooks

## Références

`REWRITE-PRINCIPLES.md`, `SPEC-WORK-ORDER.md`, `ksl-levels-convention.md`, `docs/cognito-integration-guide.md`
