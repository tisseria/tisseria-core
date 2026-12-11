## Description

Memberships produit/tenant/personne. Strategies : Hexagonal, Validator, FluentCaseTest.


Modéliser la relation **personne ↔ client (tenant) ↔ produit** : une **membership** unique par triplet `(externalId, tenantId, productId)` avec un ou plusieurs **rôles** nommés. L’identifiant interne porté partout (Effective Access, JWT interne `user_id`, API, code collaborateur console) est **`membershipId`**, un code public **`MXXX-XXXX-XXX`** (alphabet Crockford, sans I/L/O/U). **`externalId`** est le `sub` Cognito. Le **tenant** est l’identifiant technique (`tenantId`) au format **`TXXX-XXXX-XXX`** pour les nouveaux clients ; **Customer** est le libellé console (MOD-01). Les identifiants historiques (`mbr-…`, `local`, `tnt-…`) restent acceptés.

Un même tenant logique peut apparaître dans **plusieurs produits** via des associations distinctes, **sans duplication ni fusion automatique** des enregistrements.

## Concepts

| Concept | Rôle |
|---------|------|
| Personne | Humain identifié par `externalId` (Cognito `sub`) |
| Customer / Tenant | Client dans un espace produit |
| `membershipId` | Code collaborateur public `MXXX-XXXX-XXX` (principal) |
| `tenantId` | Code client public `TXXX-XXXX-XXX` |
| `Membership` | Appartenance + rôles + état (actif, suspendu, retiré) |

## Opérations (API consommateur + lecture console)

- Lister / consulter memberships **dans le produit courant** uniquement (chemins par `membershipId`).
- Créer une membership avec `externalId` + `roles`.
- Activer, suspendre, retirer une membership.
- Affecter ou retirer des rôles **existants** compatibles délégation (détail dans `roles-governance`).
- **Pas** de vue agrégée tous produits / tous clients.

## Règles métier

- Retrait membership sur un produit : **n’affecte pas** les autres produits pour le même tenant.
- Suspension ou retrait : invalide droits du contexte concerné (outbox).
- **Protéger** le dernier propriétaire (OWNER) et le dernier administrateur interne pertinent : retrait interdit si cela laisserait le client sans gouvernance (**seuils exacts à clarifier** avec ROLE).
- Collection `membership`. `_id` est un ObjectId Mongo. Index unique `(productId, tenantId, externalId)`.
- Accès humain : résolution **uniquement** par `productId` + `externalId` + `tenantId` ; pas de `userId` IAM séparé.
- Utilisateur sans membership active sur produit + tenant : refus du contexte d'accès (`403`). Un jeton Cognito valide ne fabrique pas de membership ni de rôle `OWNER`.

## Multitenancy et sécurité

- Toute requête porte `productId` ; filtrage systématique.
- Pas d’élévation de privilège par changement de `tenantId` sans nouvelle session (`session-lifecycle`).
- Gateway : après Cognito, jeton interne avec `sub` = `externalId` et `user_id` = `membershipId` lorsque la membership est connue.

## Cycle de vie membership (états)

```text
PENDING (invitation acceptée?) → ACTIVE → SUSPENDED → REMOVED
```

Transitions exactes et effets sur invitations — **aligner** avec `invitations-seat-quota`.

## Erreurs

- Membership dupliquée → conflit / idempotence selon opération.
- Retrait interdit (dernier owner) → 409 avec code stable.
- Tenant inconnu pour produit → 404.

## Transactions

Affectation rôles + journal + outbox dans une transaction lorsque plusieurs écritures couplées.

## Critères d’acceptation

MOD-01, MEM-02, AC-18, AC-19.

## Tests

- Même externalId, deux produits, tenants associés mais pas fusionnés.
- Suspension invalide contexte ; retrait produit A laisse produit B intact.
- Protection dernier propriétaire.

## Références

`provisioning`, `roles-governance`, `invitations-seat-quota`, `access-invalidation-outbox`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.