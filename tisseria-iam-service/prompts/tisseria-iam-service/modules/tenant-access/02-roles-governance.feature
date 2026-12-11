## Description

Gouvernance rôles et arbre permissions catalogue. Strategies : Hexagonal, Validator, FluentCaseTest.


Gouverner les **rôles** définis **par produit** à partir du **catalogue importé** : modules, sous-modules, permissions (`code`). Un rôle agrège un ensemble explicite de permissions ; Tisseria permet la composition (rôles système et modèles) **sans** inventer de permissions hors catalogue.

L’éditeur métier (future console) expose un **arbre** module / sous-module / permission avec sélection individuelle ou par branche, état partiel (indeterminate), compteur de sélection (ROLE-02). Cette spec fournit les **API et règles** ; pas le frontend.

## Périmètre

**Inclus :** CRUD rôles **dans le produit** ; validation chaque permission existe dans version catalogue courante ; unicité nom/code dans le produit.

**Exclus :** Édition des permissions catalogue (Security Catalog + import).

## Règles métier (CDC)

- Rôle système **OWNER**, un par produit, déclaré dans le catalogue. IAM ne le crée pas au login ni à l’approvisionnement.
- À la réception de `CatalogPermissionUpdated`, IAM relit les permissions de tous les produits et réconcilie **OWNER** : ajouter les codes absents, retirer les codes disparus, ne pas modifier une permission déjà présente.
- Les rôles personnalisés conservent ROLE-02 : une nouvelle permission de catalogue ne leur est pas ajoutée.
- Les clients affectent aux utilisateurs des **rôles existants** compatibles avec la délégation, via le **consommateur** (pas d’auto-élévation IAM).
- Permission **hors** produit ou tenant → refus.
- Modification, suppression, désactivation de rôle ou changement d’affectation → invalider tous contextes concernés.

## Rôles système vs personnalisés

- Rôles catalogués / système (ex. OWNER, MANAGER, VIEWER — **noms à figer dans catalogue ou convention**) : règles de protection spéciales.
- Rôles personnalisés tenant : voir spec `custom-roles`.

## Protection gouvernance

- Dernier **propriétaire** sur un client : empêcher suppression de rôle ou retrait qui violerait la règle (coordination `customer-membership`).
- Transfert de propriété : opération contrôlée (**workflow à clarifier**).

## Données exposées (console / API)

- Arbre permissions filtré produit + version catalogue.
- Liste rôles : nom, description, nombre de permissions, état.
- Détail rôle : permissions sélectionnées vs catalogue complet.

## Erreurs

- Permission inconnue dans catalogue courant → validation échec à la sauvegarde.
- Doublon nom rôle dans produit → conflit.
- Suppression rôle encore affecté : **à clarifier** (interdire vs cascade contrôlée).

## Critères

ROLE-01, ROLE-02, AC-11, AC-21.

## Tests

- Import nouveau catalogue avec permission supplémentaire : rôle existant inchangé.
- Modification rôle déclenche outbox invalidation.
- Arbre : sélection branche + partielle.

## Références

`catalog-import`, `custom-roles`, `customer-membership`, `access-context`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
