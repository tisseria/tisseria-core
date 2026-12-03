# Intention — catalog-format

## Description

Cette spécification définit le **format versionné** des définitions de sécurité publiées par produit. IAM importe un **bundle** cohérent ; ce dépôt est la source Git de vérité avant publication.

## Périmètre

**Inclus :** structure des fichiers par produit ; règles de validation statique ; conventions de nommage ; règles d’évolution des permissions ; exemples fictifs.

**Exclus :** endpoint REST (voir `catalog-publication` + IAM `catalog-import`) ; persistance IAM ; UI.

## Artefacts par produit (cible)

Organisation Git **à préciser** (ex. `products/<productCode>/`) mais contenu minimal :

| Fichier | Rôle |
|---------|------|
| `permissions.json` | Arborescence module → sous-module → permission (`code` stable) |
| `features.json` | Regroupements **commerciaux** (`featureCode`) référençant des permissions |
| `default-roles.json` | **Optionnel** — modèles de rôles suggérés, **sans** écrasement automatique des rôles existants côté IAM |

Métadonnées bundle (dans un manifest ou en-tête — **à clarifier**) :

- `productCode` (ex. ESCALIA, DOCFLOW)
- `catalogVersion` (version métier du catalogue pour ce produit)
- `schemaVersion` (version du schéma JSON)
- `integrity` (empreinte du bundle — algorithme **à clarifier** avec publication)

## Règles métier (CDC CAT-04)

- Chaque permission déclare `commercial: true|false`.
- Si `commercial: true`, `featureCode` **obligatoire** et doit exister dans `features.json`.
- Permissions **non commerciales** : soumises aux rôles uniquement (pas de droit commercial requis pour l’effet).
- **Omission** d’une permission dans une nouvelle version **ne supprime pas** implicitement la permission côté IAM : politique de rétention / dépréciation explicite (coordination `catalog-import`).
- **Changement de sens** d’un `code` existant : **interdit** — créer un nouveau `code` + migration documentée.

## Validation statique (outillage)

Le validateur (CI locale ou job pipeline) doit échouer si :

- Doublon de `code` par produit
- Référence `featureCode` orpheline
- Permission commerciale sans `featureCode`
- Référence circulaire ou structure module/sous-module incohérente
- `default-roles` référencent des permissions absentes

## Exemples

Fournir bundles **fictifs** distincts pour Escalia, DocFlow, Tisseria — alignés sur la **structure** CDC (module/sous-module/commercialité), **sans** copier le tableau du simulateur `app.js` comme vérité (fixtures `T1`/`Starter 1` ≠ illustrations CDC).

## Critères d’acceptation

- AC-03, AC-04 (préparation bundle) ; AC-20 via chaîne publication → IAM.

## Tests

- Jeux JSON valides / invalides versionnés dans le repo (à matérialiser sous `fixtures/` en T2).
- Contractualiser les erreurs de validation (codes stables pour CI).

## Points à clarifier

- Schéma JSON exact (JSON Schema vs règles custom).
- Layout Git vs zip du pipeline.
- Politique de version de schéma incompatible (rejeter import vs migration).

## Références

CDC §03 ; IAM `roles-governance` (évolution catalogue ne coche pas les rôles existants).