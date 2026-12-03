# Ordre de matérialisation — tisseria-security-catalog

Exécuter **avant** `catalog-import` côté IAM (dépendance de livraison, pas de lien KSL cross-repo).

| # | Dossier | Sortie KSL proposée |
|---|---------|---------------------|
| 1 | `prompts/platform-root/` | `ksl/root.project.ksl` |
| 2 | `prompts/tisseria-security-catalog/` | `tisseria-security-catalog.project.ksl` |
| 3 | `.../modules/catalog/module/` | `catalog.module.ksl` |
| 4 | `.../specs/catalog-format/` | `catalog-format.spec.ksl` |
| 5 | `.../specs/catalog-publication/` | `catalog-publication.spec.ksl` |

**Livrable runtime :** bundle Git validé + pipeline qui appelle l’API IAM documentée dans `catalog-import` (repo `tisseria-iam-service`).