## Description

Trials et options commerciales. Strategies : Hexagonal, Validator, FluentCaseTest.


Gérer les **essais** et options temporaires : activation automatique lorsque le consommateur y est **autorisé**, ou **demande PENDING** nécessitant approbation administrateur (features, durée, limites).

Aucune création spontanée depuis la console. **Annulation commerciale** : droits **maintenus jusqu’à fin de période** (fin **exclusive**) — ne pas confondre avec suspension sécurité ni révocation immédiate (TRIAL-03, simulateur TR-002).

## Cycle de vie trial

```text
PENDING → ACTIVE | REJECTED
ACTIVE → CANCELLED (commercial) | EXPIRED
CANCELLED + période non échue → droits encore actifs (simulateur)
```

Dates : `start` inclus, `end` **exclus** (`db.day < end` pour droits actifs — aligné simulateur `active()`).

## Flux — demande (TR-001)

1. Consommateur → IAM : demande trial (features demandées, durée max autorisée).
2. IAM crée PENDING (audit).
3. Admin approuve : features subset permises, durée, limites → ACTIVE avec `start`/`end`.
4. Admin refuse : motif obligatoire, REJECTED tracé.
5. Consommateur peut demander annulation commerciale → CANCELLED, droits jusqu’à `end`.

## Flux — activation auto (TRIAL-01 CDC-ref)

- Si politique produit l’autorise : passage direct ACTIVE sans PENDING (**détail produit à clarifier**).

## Interaction accès effectif

- Features trial **s’ajoutent** aux features forfait pour résolution (`rights(s)` simulateur).
- Expiration (`db.day >= end`) : refus immédiat même si watcher retardé (DCT : validité = échéance réelle).
- **Ne pas** changer rôle attribué lors d’un trial.

## Politiques ouvertes (documenter, ne pas inventer)

- Cumul plusieurs trials / options.
- Éligibilité renouvellement trial.
- Accès ressources existantes après réduction droits.

## Critères

TRIAL-01–03, AC-13, AC-23 ; recette simulateur Escalia TR-001 / date 2026-12-12.

## Tests

- Approbation TR-001 → OCR autorisé au diagnostic.
- Après `end` simulé → refus même sans watcher.
- Annulation commerciale avant `end` → droits encore présents.

## Références

`entitlement-resolution`, `expiry-watcher`, `access-context`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
