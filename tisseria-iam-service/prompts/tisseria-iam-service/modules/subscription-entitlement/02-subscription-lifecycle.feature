## Description

Abonnements API consommateur, idempotence. Strategies : Hexagonal, Validator, FluentCaseTest.


Gérer le **cycle de vie des abonnements** : liaison `(productId, tenantId)` → forfait **nom** + **version** épinglée, changements d’offre initiés par **API consommateur** après validation paiement/éligibilité **hors IAM**.

Console : **lecture seule** + historique ; **aucun** changement direct depuis Tisseria (SUB-02, AC-22).

## Flux — changement d’abonnement (Annexe CDC)

1. Client demande changement via produit.
2. Consommateur valide paiement / éligibilité métier.
3. Consommateur appelle IAM avec transition demandée (idempotence).
4. IAM vérifie : produit, tenant, forfait cible, transition autorisée.
5. Application idempotente, audit, **invalidation** contextes touchés.
6. Réponse au consommateur.

## Idempotence

Clé idempotence consommateur obligatoire ; rejouer même requête → même état final sans double effet.

## États abonnement

```text
ACTIVE (défaut après souscription) → … transitions …
```

Détail des transitions (upgrade/downgrade/suspend) — **à formaliser dans KSL** sans inventer toutes les transitions : au minimum **changement forfait/version** avec traçabilité avant/après.

## Règles

- Un tenant a au plus **un** abonnement actif par produit (**à confirmer** CDC diagramme).
- Suspension sécurité ≠ annulation commerciale trial (distinct TRIAL-03).

## Transaction

Changement abonnement + outbox même transaction Mongo si invalidation requise.

## Critères

SUB-01/02, AC-14, AC-22.

## Tests

- Idempotence double POST.
- Console endpoint read-only refuse PATCH.
- Historique avant/après.

## Références

`plan-versioning`, `customer-membership`, `access-invalidation-outbox`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
