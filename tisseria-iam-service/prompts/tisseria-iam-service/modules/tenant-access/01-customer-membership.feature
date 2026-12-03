## Description

Memberships produit/tenant/user. Strategies : Hexagonal, Validator, FluentCaseTest.


Modéliser la relation **utilisateur ↔ client (tenant) ↔ produit** : une **membership** unique par triplet `(userId, tenantId, productId)` avec un ou plusieurs **rôles** nommés. Le **tenant** est l’identifiant technique (`tenantId`) ; **Customer** est le libellé console (MOD-01).

Un même tenant logique peut apparaître dans **plusieurs produits** via des associations distinctes, **sans duplication ni fusion automatique** des enregistrements.

## Concepts

| Concept | Rôle |
|---------|------|
| `User` | Personne réutilisable après preuve d’identité (lien Cognito `sub`) |
| `Customer` / Tenant | Client dans un espace produit |
| `Membership` | Appartenance + rôles + état (actif, suspendu, retiré) |

## Opérations (API consommateur + lecture console)

- Lister / consulter memberships **dans le produit courant** uniquement.
- Activer, suspendre, retirer une membership.
- Affecter ou retirer des rôles **existants** compatibles délégation (détail dans `roles-governance`).
- **Pas** de vue agrégée tous produits / tous clients.

## Règles métier

- Retrait membership sur un produit : **n’affecte pas** les autres produits pour le même tenant.
- Suspension ou retrait : invalide droits du contexte concerné (outbox).
- **Protéger** le dernier propriétaire (OWNER) et le dernier administrateur interne pertinent : retrait interdit si cela laisserait le client sans gouvernance (**seuils exacts à clarifier** avec ROLE).
- Utilisateur sans membership active sur produit + tenant : refus contexte auth.

## Multitenancy et sécurité

- Toute requête porte `productId` ; filtrage systématique.
- Pas d’élévation de privilège par changement de `tenantId` sans nouvelle session (`session-lifecycle`).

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

- Même user, deux produits, tenants associés mais pas fusionnés.
- Suspension invalide contexte ; retrait produit A laisse produit B intact.
- Protection dernier propriétaire.

## Références

`provisioning`, `roles-governance`, `invitations-seat-quota`, `access-invalidation-outbox`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
