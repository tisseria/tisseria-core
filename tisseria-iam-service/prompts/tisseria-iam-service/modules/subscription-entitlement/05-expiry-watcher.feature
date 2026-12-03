## Description

Watcher expirations + outbox. Strategies : Hexagonal, FluentCaseTest, scheduling adaptor (nom catalogue Yadra à confirmer).


**Surveiller** (scheduler / job interne — implémentation **à clarifier**) les échéances des abonnements, trials et droits temporaires. Lorsqu’une échéance est atteinte (date courante ≥ fin exclusive), **mettre à jour les statuts** persistés et enregistrer **`AccessContextInvalidated`** dans l’outbox Mongo dans la **même transaction** que le changement d’état pertinent (DCT §04).

La **validité réelle** des droits pour les requêtes synchrones repose sur les **dates** : même si le watcher est en retard, `access-context` / `entitlement-resolution` doivent refuser après échéance (AC-13, intention trials).

## Périmètre déclencheur

- Trial / option : passage EXPIRED à `end`.
- Abonnement : transitions définies par lifecycle (**à ne pas dupliquer** toute la logique SUB — watcher complète les échéances temporelles).
- Renouvellements commerciaux : **hors** watcher (produit).

## Flux nominal

1. Job identifie entités dont `end <= now` (timezone/UTC **à clarifier** — recommandation UTC borne exclusive comme simulateur).
2. Pour chaque lot borné : transaction Mongo update status + insert outbox events (contextes affectés : au minimum `(productId, tenantId)` et dimensions user si nécessaire — **aligner** `access-invalidation-outbox`).
3. Publisher Kafka (async, at-least-once).

## Concurrence

- Idempotence watcher : retraiter même expiration sans double effet incohérent.
- Coordination avec requêtes en cours : refus synchrone prime.

## Scheduler

- Fréquence, leader election, monitoring : **détails d’implémentation** (DCT reporte) — intention exige au minimum observabilité des retards (métrique `expiry_lag`).

## Critères

TRIAL-01 (expiration), DCT surveillance expirations, AC-13.

## Tests

- Trial end = demain ; aujourd’hui actif ; lendemain refus sans attendre watcher.
- Watcher run : statut EXPIRED + message outbox présent.

## Références

`trials-options`, `access-invalidation-outbox`, `subscription-lifecycle`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
