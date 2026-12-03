# Intention — module catalog (Security Catalog)

## Description

Le module **catalog** regroupe deux capacités complémentaires : **catalog-format** (structure, validation statique, fixtures) et **catalog-publication** (gouvernance humaine + pipeline vers IAM). Ensemble ils forment la chaîne « définition → validation → promotion » sans composant runtime catalogue.

## Specs du module

| Spec | Rôle |
|------|------|
| `catalog-format` | Schéma JSON, règles unicité/références, exemples par produit |
| `catalog-publication` | Revue, approbation, idempotence, appel REST IAM |

## Ordre de formalize

1. `catalog-format`
2. `catalog-publication` (dépend du format et du contrat REST décrit en intention ; contrat OpenAPI **à clarifier** avec IAM)

## Intégration IAM

Consommateur unique côté runtime : **`catalog-import`** (`tisseria-iam-service`). Les intentions IAM et catalogue doivent décrire le **même** bundle (fichiers, version, intégrité).

## Références

CDC CAT-04 ; AC-03, AC-04.