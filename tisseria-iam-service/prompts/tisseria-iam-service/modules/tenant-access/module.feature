## Description

Le module **tenant-access** gère l’appartenance des **utilisateurs** aux **clients (tenants)** dans le périmètre d’un **produit** : memberships, invitations et quotas de sièges, composition et gouvernance des **rôles** (y compris rôles personnalisés), dans le respect du catalogue importé.

Il ne calcule pas les droits commerciaux (module `subscription-entitlement`) ni l’accès effectif final (module `effective-access`), mais fournit les **affectations de rôles** et l’état membership qui alimentent ces calculs.

## Ordre de travail

1. `01-customer-membership.feature` — après product-identity/05-provisioning.feature
2. `02-roles-governance.feature` — après product-identity/03-catalog-import.feature
3. `03-invitations-seat-quota.feature` — après 01-customer-membership.feature + subscription-entitlement/04-entitlement-resolution.feature
4. `04-custom-roles.feature` — après 02-roles-governance.feature

Travailler **`module.feature` d’abord**, puis les fichiers dans cet ordre.

## Specs

| Spec | Responsabilité |
|------|----------------|
| `customer-membership` | Tenant, user, membership multi-produit, suspension/retrait |
| `roles-governance` | Rôles par produit à partir du catalogue, arbre permissions |
| `invitations-seat-quota` | Invitations consommateur, limite MAX_USERS / quota sièges |
| `custom-roles` | Rôles spécifiques tenant, demandes de rôle |


## Frontières

- Consultation **strictement par produit** : pas de liste clients globale (ADM-03).
- Retrait d’un produit pour un tenant n’affecte pas les autres produits (MOD-01).
- Toute mutation impactant rôles/membership → invalidation via `access-invalidation-outbox`.

## Références

CDC MOD-01, MEM-02, ROLE-01/02, QUO-01 (CDC-ref) ; DCT database per service.

## Stack

| Élément | Valeur |
|---------|--------|
| Langage | **Java 25** (LTS) |
| Framework | **Spring Boot 4.2** (BOM 4.2.x) |
| Build | **Maven** |
| Forme | Hexagone dans le monolithe IAM |

**Interdit :** Kotlin, Gradle, multi-runtime.
