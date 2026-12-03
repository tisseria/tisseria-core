## Description

Filtres authZ, logging structuré, métriques, tests NFR. Strategies : Hexagonal, FluentCaseTest.


Transversal **sécurité et exploitation** des APIs IAM : vérification systématique **issuer, audience, produit, tenant, membership, session**, moindre privilège, séparation environnements, logs **sans secrets** ni JWT complets.

Prépare la **frontière** avec le futur **service Audit** (OBS-03) sans l’implémenter : émission d’événements d’audit fonctionnels ou export vers file d’audit — **mécanisme à clarifier**.

## Contrôles d’appel (chaque API sensible)

| Contrôle | Échec |
|----------|--------|
| Identité consommateur / admin | 401/403 |
| `productId` cohérent token + route | 403 |
| `tenantId` ∈ memberships autorisées | 403 |
| Session non révoquée | 401 |
| Séparation dev / nprod / prod (config) | rejet cross-env |

## Journalisation

Pour actions mutantes et diagnostics sensibles :

- acteur (type + id)
- cible `(productId, tenantId, userId?)`
- action, résultat (succès/échec/code)
- horodatage UTC
- corrélation `correlationId`
- avant/après **résumé** (pas de dump secrets)

## Métriques (OBS-04 partiel)

Menu statistiques métier **non défini** en phase 1 (CDC : menu conservé sans contenu). Collecter néanmoins métriques techniques **internes** :

- latence résolution access-context
- taux refus authZ
- délai publication outbox
- lag watcher expiration
- erreurs Cognito / Kafka / Mongo (compteurs)

**Pas** exposer métriques cache HIT consommateur distant (OBS-03).

## Tests non fonctionnels documentés

- Concurrence double mutation membership
- Isolation produit : token produit A ne lit pas tenant B
- Pannes Redis/Kafka : comportement attendu (refus vs dégradation selon `cache-contract`)
- Restauration après crash publisher outbox

## Objectifs SLO (ouverts — docs/README)

Disponibilité, latence P95 access-context, délai révocation, rétention logs — **ne pas fixer de chiffres** sans décision produit.

## Hors périmètre

- Implémentation service Audit
- Dashboard Grafana obligatoire (artefact optionnel)

## Critères

SEC-01/02 (CDC-ref), OBS-03, OPS-01, AC-16/17.

## Références

Toutes specs mutantes ; `access-context`, `access-invalidation-outbox`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
