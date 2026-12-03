# Principes d’architecture — matérialisation IAM (T2)

À transmettre via les `*.feature` et les `strategies` dans chaque `*.spec.ksl`. **Ne pas** recopier une hiérarchie exhaustive de classes : prescrire exigences, comportements et frontières.

## Préséance documentaire (scellée v1.0)

| Priorité | Document | Rôle |
|----------|----------|------|
| 1 | `docs/Tisseria-IAM-Cahier-des-charges-v1.0.pdf` | Exigences fonctionnelles, modèle, scénarios métier |
| 2 | `docs/Tisseria-IAM-Annexe-Cognito-v1.0-scenarios.pdf` | JWT, M2M, tokens, AccessContext sync, cache, sessions Cognito |
| 3 | `docs/tisseria-iam-conception-technique-v1.0.pdf` (DCT) | Stack infra (Mongo, Redis, Kafka, Vault, outbox) si non contredit |
| 4 | `docs/Tisseria-Cognito-Java-v1.0.zip` | Illustration d’intégration — **pas** contrat définitif |
| — | CDC v0.6, simulateur | Historique / non normatif |

Les **JWT contextualisés Tisseria** (ancienne conception) sont **obsolètes** (CDC v1.0 p.1, AUTH-01).

## Stack runtime (scellée — tous repos Tisseria)

| Élément | Décision |
|---------|----------|
| Langage | **Java 25** (LTS) |
| Framework | **Spring Boot 4.2** (BOM 4.2.x) |
| Build | **Maven** |
| Forme | Monolithe modulaire, une application, un déploiement |
| Interdit | Kotlin, Gradle, multi-langage |

Même techno pour `tisseria-iam-service`, `tisseria-security-catalog`, `tisseria-iam-lib`.

## Stack plateforme (DCT + CDC v1.0)

| Élément | Décision |
|---------|----------|
| IdP | **Amazon Cognito** — **seul** émetteur de JWT |
| IAM | Authz métier, AccessContext REST ; **aucun JWT propriétaire** |
| User Pool | **Un pool par environnement** (DEV/TEST/PROD) ; App Clients distincts humain / machine |
| Produit | Identifié via **Client ID** Cognito enregistré dans IAM |
| Persistance | MongoDB RS ; **pas** de collection métier de sessions Cognito |
| Secrets | HashiCorp Vault (Client Secret machine, etc.) |
| Cache IAM | Redis privé optionnel ; consommateurs **ne lisent pas** le cache IAM |
| Cache produit | Redis (ou équivalent) **chez le consommateur** |
| Événements | Kafka ; **seul** `AccessContextInvalidated` ; outbox Mongo ; **jamais** un AccessContext dans Kafka |
| Lib M2M | Artefact Maven **`tisseria-iam-lib`** (repo séparé) ; `@EnableTisseriaM2MClient` |
| Catalogue | Import REST depuis Security Catalog (repo séparé) |

**À ne pas figer** sauf décision scellée : routes OpenAPI exactes, TTL numériques, scheduling publisher, preuve technique additionnelle AccessContext (`jti` / marqueur révocation — **à formaliser**). Patch exact du BOM Spring 4.2.x : celui stable au moment du build.

## Hexagone (cible)

- **Domaine** : invariants métier ; pas de `sub` Cognito, `sid`, Client Secret comme attributs du modèle métier.
- **Application** : use cases ; ports entrants API vs adapters REST.
- **Infrastructure** : Cognito SDK (orchestration auth humaine côté IAM), Mongo, Redis, Kafka, Vault, JWKS.
- Identifiants techniques Cognito restent **ports / adapters**.

## Cognito vs IAM vs produit vs lib

| Composant | Responsabilité |
|-----------|----------------|
| **Cognito** | Identité, credentials, sessions auth, émission JWT (user + machine) |
| **IAM Service** | Produits, clients, memberships, rôles, catalogue, forfaits, abonnements, **AccessContext** |
| **Produit consommateur** | Règles métier, ressources, **cache des droits** |
| **tisseria-iam-lib** | JAR : OAuth2 Client Credentials, cache token machine, RestClient — **pas** de logique métier IAM |

| Cognito | IAM |
|---------|-----|
| User Pool par env, App Clients humain/machine | Enregistrement Client ID ↔ `productCode` |
| JWT Access/ID/Refresh utilisateur ; Access machine (sans refresh) | Validation JWT ; résolution membership + droits ; réponse AccessContext JSON |
| Cognito Groups | **Interdits** pour autorisations métier |
| MFA TOTP DEV ; email/SMS/fédération reportés | Orchestration auth native ; pas de rôles/permissions/quotas dans le JWT |

## M2M

- Grant `client_credentials` ; Resource Server `tisseria-iam` ; scopes techniques (ex. `tisseria-iam/authentication`, `provisioning`, `catalog.publish`, `session.manage`) — **aucun droit métier utilisateur**.
- Machine Access Token ≠ User Access Token : **jamais** substitution implicite.
- Opérations techniques (auth orchestration, provisioning, publish catalogue…) vs opérations **au nom d’un utilisateur** (JWT user + AccessContext).

## Multitenancy

- Contexte : **produit** (via `client_id`) + **tenant** + **utilisateur** (`sub` → `userId`).
- Changement de tenant : **même JWT Cognito** possible ; IAM vérifie membership du nouveau tenant (AUTH-02).
- Refus par défaut si contexte incomplet, membership absente, droit commercial manquant ou révocation technique.

## Tests (attendus en spec)

- Unitaires : entitlement, AccessContext, validateurs catalogue, scopes M2M.
- Intégration : Mongo + outbox ; stub Cognito/JWKS ; MISS/HIT cache ; invalidation Kafka.
- Simulateur : non normatif pour JWT/AccessContext v1.0.

## Références

- CDC v1.0, Annexe Cognito v1.0, DCT v1.0 sous `docs/`
- `docs/cognito-integration-guide.md`
