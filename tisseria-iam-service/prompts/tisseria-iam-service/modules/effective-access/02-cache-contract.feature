## Description

Contrat cache consommateur AccessContext (MISS/HIT/invalidation). Strategies : Hexagonal, FluentCaseTest.


Contrat du **cache AccessContext côté consommateur** (CDC CACHE-01–05, Annexe scénarios 3–5). Chaque produit possède son cache ; IAM reste **source de vérité**. IAM peut avoir un cache Redis **interne** optionnel, **non** exposé.

`tisseria-iam-lib` gère le **cache du token machine**, pas le cache AccessContext utilisateur.

## Principes

| Règle | Détail |
|-------|--------|
| Propriété | Consommateur propriétaire du cache droits |
| HIT valide | Réutilisation **sans** nouvel appel IAM ; JWT **revalidé** à chaque requête |
| MISS / expiré / invalidé | GET AccessContext synchrone puis réécriture cache |
| Invalidation | Événement Kafka `AccessContextInvalidated` → purge locale ; **jamais** un nouvel AccessContext dans Kafka |
| Isolation | Clé au minimum `productId` + `tenantId` + `userId` (+ version catalogue / invalidationId) |
| Fraîcheur | TTL borné par **min**(`exp` JWT Cognito, `validUntil`, échéance commerciale, plafond politique) — valeurs numériques **à clarifier** |

## Scénario — HIT (Annexe)

| Élément | Contenu |
|---------|---------|
| **Déclencheur** | Nouvelle requête métier même user/tenant |
| **Ordre** | Valider JWT → HIT cache → contrôle permission local → **pas** d’appel IAM |
| **Échec** | Entrée expirée → traiter comme MISS |

## Scénario — Invalidation puis reconstruction (Annexe scénario 5)

| Élément | Contenu |
|---------|---------|
| **Déclencheur** | Mutation droits IAM (rôle, membership, forfait…) |
| **Async** | Outbox → Kafka invalidation ciblée |
| **Sync suite** | Prochaine requête : purge déjà faite ou entrée absente → GET AccessContext → réécriture cache → contrôle métier |
| **Interdit** | Propager le nouvel AccessContext dans l’événement |

## Panne IAM

- Ne **pas** prolonger indéfiniment un contexte périmé.
- Cache encore frais selon contrat → dégradation contrôlée possible.
- Sinon refus distinct « IAM unavailable » vs « permission denied » (codes **à stabiliser**).

## Anti stale-event

Ignorer invalidations anciennes vs `invalidationId` / version plus récente.

## Livrable

Documentation contrat + tests MISS/HIT/invalidation.  
**Pas** d’embarquer la logique métier IAM dans `tisseria-iam-lib`.

## Critères

CACHE-01–05, AC-08, AC-16.

## Références

`access-invalidation-outbox`, `access-context`, Annexe Cognito v1.0

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
