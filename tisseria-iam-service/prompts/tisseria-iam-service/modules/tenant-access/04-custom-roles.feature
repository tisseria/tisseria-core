## Description

Rôles personnalisés tenant. Strategies : Hexagonal, Validator, FluentCaseTest.


Permettre des **rôles personnalisés** par client (tenant) dans les limites du catalogue et de la délégation : composition explicite de permissions déjà définies pour le produit, **sans** permissions inventées ni extension du catalogue.

Le simulateur montre des « demandes de rôles » illustratives ; en V1 cible, formaliser si les **demandes** sont un workflow API consommateur, une file d’approbation IAM, ou les deux (**à clarifier** — SEQ-14 CDC-ref).

## Périmètre

**Inclus :** création / modification / désactivation de rôles **scoped** `(productId, tenantId)` ; validation contre catalogue ; affectation via membership.

**Exclus :** permissions non présentes dans catalogue importé ; rôles globaux produit (voir `roles-governance`).

## Règles

- Unicité nom de rôle **dans** `(productId, tenantId)`.
- Même règle d’**évolution catalogue** : pas d’auto-ajout de nouvelles permissions aux rôles custom existants.
- Suppression ou réduction permissions : invalide contextes.
- Réduction de forfait / rôle custom plus riche que autorisé : **à clarifier** (rétention rôle vs révocation permissions devenues commercialement indisponibles).

## Relation rôles système

- Les rôles système (OWNER, …) ne sont pas des custom roles ; un client peut avoir **plusieurs** rôles custom + système sur une membership (simulateur utilise un seul nom de rôle — modèle IAM **à clarifier** : liste de rôles vs rôle unique).

## Demande de rôle (si retenu)

1. Utilisateur ou consommateur ouvre demande avec rôle cible et justification.
2. Approbateur autorisé approuve / refuse (motif tracé).
3. Application met à jour membership.

## Critères

ROLE-01, SEQ-14, AC-11.

## Tests

- Custom role avec permission commerciale sans droit → refus à l’usage dans `access-context`, pas à la création si non vérifié — **à trancher** (fail à la création recommandé).

## Références

`roles-governance`, `customer-membership`, `entitlement-resolution`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
