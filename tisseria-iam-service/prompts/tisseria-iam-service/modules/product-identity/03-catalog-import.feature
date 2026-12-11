## Description

API import catalogue + persistance + outbox. Strategies : Hexagonal, Validator, FluentCaseTest, TransactionalOutbox (si stratégie catalogue Yadra — sinon documenter dans spec).


Point d’entrée runtime du **Security Catalog** dans IAM : réception d’un bundle validé (permissions, features, éventuels default-roles) via **REST sécurisé** (pipeline approuvé), vérification d’intégrité, **import atomique et idempotent**, mise à jour de la version catalogue consultable (CDC CAT-04 : version + dernière synchronisation).

Aucun CRUD manuel console. Aucun événement Kafka « Security Catalog » ; les impacts d’accès passent par **`AccessContextInvalidated`** après mutation réussie.

## Contrat d’entrée (aligné Security Catalog)

Même sémantique que `catalog-format` + `catalog-publication` :

- `productCode`, `catalogVersion`, `schemaVersion`, `integrity`
- Fichiers : `permissions.json`, `features.json`, `default-roles.json?`

**OpenAPI exacte — à clarifier** ; en attendant : rejeter tout payload incomplet ou signature invalide.

## Flux nominal

1. Authentifier l’appelant pipeline (mécanisme **à clarifier**).
2. Valider schéma + règles métier (commercial ↔ featureCode).
3. Comparer avec version courante : idempotence si identique.
4. Transaction Mongo : persister nouveau catalogue ; enregistrer outbox invalidation pour tous contextes du produit affectés.
5. Répondre résultat observable (version active, horodatage sync).

## Règles métier

- Rejeter incohérence ; **ne pas** corrompre la version précédente.
- « Repository indisponible » (intention antérieure) : interprétation **fail-closed** — si import ne peut pas être attesté complet, conserver version précédente (préciser si cela vise Git ou store IAM dans runbook).
- Évolution catalogue du rôle **OWNER** : ajout des permissions nouvelles, retrait de celles qui n’existent plus, aucune réécriture d’une permission déjà enregistrée. Les rôles personnalisés restent sous ROLE-02.
- `default-roles` : ne pas écraser rôles tenant existants sans politique explicite (**à clarifier**).

## Erreurs

| Code situation | Comportement |
|----------------|--------------|
| Signature / intégrité KO | 4xx, pas de changement |
| Schéma incompatible | 4xx, message actionnable |
| Permission commercial sans feature | 4xx |
| Concurrence deux imports | Un gagnant ; l’autre retry ou conflit |

## Transaction

Import + entrées outbox dans **même transaction** multi-documents (DCT).

## Tests

- Jeux fixtures Security Catalog valides/invalides.
- Idempotence double POST.
- Vérifier invalidation outbox déclenchée.

## Critères

CAT-01–04, AC-03, AC-04, AC-20.

## Références

Security Catalog `catalog-publication` ; `roles-governance`, `access-invalidation-outbox`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
