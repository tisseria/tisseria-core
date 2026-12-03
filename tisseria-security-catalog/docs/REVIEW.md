# REVIEW — Security Catalog (post-refonte prompts)

**27/11/2026** — prompts refondus ; KSL specs non générées.

## Périmètre

- Format canonique des artefacts sécurité (`catalog-format`).
- Pipeline publication / immutabilité (`catalog-publication`).
- **Hors scope :** exécution des politiques IAM, cache, Kafka.

## Alignement CDC

| Exigence | Spec | Statut relecture |
|----------|------|------------------|
| CAT-01–04 | format + publication | OK intentions |
| AC-03/04 | publication + consommation IAM | OK — contrat REST à préciser en T1 |

## Points ouverts

1. Schéma JSON vs OpenAPI pour import automatique.
2. Versioning bundle (semver vs hash) pour `catalog-import`.
3. Signature / provenance des bundles (SEC) — à étendre si exigé CDC phase ultérieure.

## Actions

1. Dry-run Yadra sur `prompts/`.
2. T1 `catalog-format` puis `catalog-publication`.
3. Publier premier bundle de test pour débloquer IAM phase 1 spec 3.