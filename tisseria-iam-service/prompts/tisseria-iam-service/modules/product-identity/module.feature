## Description

Le module **product-identity** pose les fondations : faire exister Tisseria et ses produits dans IAM (Client ID Cognito ↔ produit), importer le catalogue, accueillir les clients provisonnés, orchestrer l’**authentification Cognito** (humain), valider le **M2M** côté serveur, et gérer le **cycle de contexte** (changement de tenant, fin de session Cognito) **sans** JWT propriétaire ni collection Mongo de sessions.

C’est le module **amont** de `tenant-access`, `subscription-entitlement` et `effective-access`.

## Ordre de travail

1. `01-bootstrap.feature` — après platform-root + service
2. `02-product-registration.feature` — après bootstrap.feature
3. `03-catalog-import.feature` — après product-registration.feature ; Security Catalog publié
4. `04-machine-authentication.feature` — après product-registration.feature
5. `05-provisioning.feature` — après machine-authentication.feature ; ports membership/plan
6. `06-authentication-context.feature` — T1 après provisioning.feature ; T2 après tenant-access/01-customer-membership.feature
7. `07-session-lifecycle.feature` — après authentication-context.feature

Travailler **`module.feature` d’abord**, puis les fichiers dans cet ordre.

## Integrations critiques

- **Cognito** : unique émetteur JWT ; IAM valide et orchestre (SDK) sans émettre de JWT.
- **REST catalogue** : port entrant sécurisé pipeline (souvent M2M `catalog.publish`).
- **Mongo** : produits, Client IDs, versions catalogue — **pas** sessions Cognito.
- **Vault** : secrets App Clients.

## Hors périmètre module

Rôles détaillés, forfaits, AccessContext complet (modules aval) ; JAR `tisseria-iam-lib` (autre repo).

## Références

CDC v1.0 INT, REG, AUTH, CAT ; Annexe Cognito v1.0 ; DCT §01.

## Stack

| Élément | Valeur |
|---------|--------|
| Langage | **Java 25** (LTS) |
| Framework | **Spring Boot 4.2** (BOM 4.2.x) |
| Build | **Maven** |
| Forme | Hexagone dans le monolithe IAM |

**Interdit :** Kotlin, Gradle, multi-runtime.
