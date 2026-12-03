## Description

**tisseria-iam-service** est le monolithe backend qui mutualise l’IAM pour plusieurs produits Tisseria. Il expose des API REST aux produits consommateurs et une lecture opérationnelle pour la future console (hors scope code UI). Il persiste produits, clients, memberships, rôles, forfaits versionnés, abonnements, trials, et calcule les **AccessContext** sur demande (**JSON**, jamais un JWT IAM).

Quatre modules internes :

| Module | Responsabilité |
|--------|----------------|
| `product-identity` | Produit + Client ID Cognito, import catalogue, provisioning, orchestration auth Cognito, **M2M côté serveur**, cycle contexte/tenant (sans session Mongo) |
| `tenant-access` | Membership, invitations/quota sièges, rôles |
| `subscription-entitlement` | Forfaits, abonnements, trials, entitlements, expiry watcher |
| `effective-access` | AccessContext REST, contrat cache consommateur, outbox invalidation, observabilité |

## Ordre de travail

1. `platform-root.feature`
2. `tisseria-iam-service.feature` (ce fichier)
3. `modules/product-identity/module.feature` puis `01` → `07`
4. `modules/tenant-access/module.feature` puis `01` → `04` (`01-customer-membership` avant T2 auth)
5. `modules/subscription-entitlement/module.feature` puis `01` → `05`
6. `modules/effective-access/module.feature` puis `01` → `04`

L’ordre détaillé est dans chaque `module.feature`.

## Règles transverses

- **Refus par défaut** sur autorisation.
- Cognito = seul JWT ; validation `signature`, `iss`, `exp`, `token_use`, `client_id`.
- Aucun rôle / permission / quota dans les JWT ; **pas** de Cognito Groups métier.
- Machine Access Token pour opérations **techniques** ; User Access Token + AccessContext pour opérations **utilisateur**.
- Abonnements : changements initiés par **API consommateur** (CDC SUB-02) ; console **lecture seule** sur abonnements ; pas de « Créer un client » console (REG-03).
- Un seul événement Kafka : **AccessContextInvalidated**.
- Catalogue : import REST.

## Stack scellée

| Élément | Valeur |
|---------|--------|
| Langage | **Java 25** (LTS) |
| Framework | **Spring Boot 4.2** (BOM 4.2.x) |
| Build | **Maven** |
| Forme | Monolithe modulaire hexagonal |
| IdP | Amazon Cognito — **seul** émetteur JWT |
| Persistance | MongoDB RS + transactions ; **pas** de sessions Cognito en base |
| Cache IAM | Redis privé optionnel |
| Événements | Kafka — uniquement `AccessContextInvalidated` (outbox Mongo) |
| Secrets | HashiCorp Vault |
| Lib M2M | `tisseria-iam-lib` (repo Maven séparé) |

**Interdit :** Kotlin, Gradle, multi-runtime. Identique `tisseria-security-catalog` et `tisseria-iam-lib`.

## Ce que les docs ne figent pas (ne pas inventer en T2)

Routes OpenAPI exactes, TTL numériques, preuve technique additionnelle AccessContext / révocation hors ligne (`jti`, marqueur), coexistence multi-sessions, scheduling publisher outbox, numéro de patch exact du BOM Spring 4.2.x.

## Références

CDC v1.0 ; Annexe Cognito v1.0 ; DCT ; `SPEC-WORK-ORDER.md` ; `REWRITE-PRINCIPLES.md`
