# Traçabilité — Security Catalog

| Intention (prompts) | Sortie KSL proposée | CDC / AC |
|---------------------|---------------------|----------|
| `prompts/platform-root` | `root.project.ksl` | Vision §8 |
| `prompts/tisseria-security-catalog` | `tisseria-security-catalog.project.ksl` | CAT-01–04 |
| `.../catalog/module` | `catalog.module.ksl` | CAT |
| `.../catalog-format` | `catalog-format.spec.ksl` | CAT-01–04, AC-03/04 |
| `.../catalog-publication` | `catalog-publication.spec.ksl` | CAT-04, AC-03/04/20 (via IAM) |

**Consommation IAM :** `tisseria-iam-service` → `catalog-import.spec.ksl`