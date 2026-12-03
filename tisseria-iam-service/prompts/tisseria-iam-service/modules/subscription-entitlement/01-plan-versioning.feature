## Description

Forfaits versionnés. Strategies : Hexagonal, Validator, FluentCaseTest.


Définir et **versionner** les **forfaits** (plans) par produit : chaque version est **immuable** une fois publiée ; un client reste épinglé sur la **version** souscrite jusqu’à migration explicite (SUB-02, simulateur `plan.v`).

La composition d’un forfait s’appuie sur les **features commerciales** du catalogue importé et sur des **limites** (ex. nombre de collaborateurs MAX_USERS).

## Opérations

- **Créer** un nouveau forfait (nom stable).
- **Publier une nouvelle version** d’un forfait existant : incrément `version`, jeu de `featureCode` + limites ; **ne modifie pas** les abonnements déjà sur version antérieure (simulateur `savePlan`).
- **Consultation** : liste forfaits / versions par produit (console + API).

## Règles (PLAN-01–03 CDC)

- Permissions **non commerciales** du catalogue : **pas** besoin d’être listées dans le forfait pour être effectives **via les rôles** ; seules les **commercial** passent par droit commercial.
- Un forfait référence uniquement des `featureCode` présents dans `features.json` du catalogue courant.
- Nom de forfait stable entre versions ; pas de renommage silencieux sur publication version.

## Hors périmètre

- Tarification, facturation, encaissement.
- Changement d’abonnement client (→ `subscription-lifecycle`).

## Erreurs

- Feature inconnue → rejet à la publication version.
- Version dupliquée → conflit.

## Effets

- Nouvelle version forfait **sans** impact automatique sur abonnements existants.
- Migration d’abonnements vers nouvelle version : **politique ouverte** (docs/README) — opération explicite consommateur, **à clarifier**.

## Critères

PLAN-01–03, AC-12.

## Tests

- Publier Pro v2 : abonnement sur Pro v1 garde features v1.
- Feature retirée catalogue : forfait version existante conserve référence tant qu’import ne l’invalide pas — **à clarifier** avec `catalog-import`.

## Références

`catalog-import`, `subscription-lifecycle`, `entitlement-resolution`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
