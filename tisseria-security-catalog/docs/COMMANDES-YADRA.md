# COMMANDES-YADRA — tisseria-security-catalog

Workspace autonome. Yadra **0.1.15**. Stack scellée : **Java 25** / **Maven** / **Spring Boot 4.2** (identique IAM / iam-lib).

## Enregistrement

```bash
yadra project add tisseria-security-catalog \
  --ksl-project-home /Users/mac/IdeaProjects/tisseria/tisseria/tisseria-security-catalog/ksl \
  --project-home /Users/mac/IdeaProjects/tisseria/tisseria/tisseria-security-catalog \
  --no-current

yadra project use tisseria-security-catalog
eval "$(yadra project export)"
```

## Avant régénération

Supprimer les anciens `ksl/` (notamment tout `stack` kotlin/gradle), puis :

```bash
cd /Users/mac/IdeaProjects/tisseria/tisseria/tisseria-security-catalog
yadra make prompts/ --dry-run --skip-llm --format json --no-gate
```

## Make Vague A

```bash
yadra make prompts/platform-root/feature.yadra.md --step t1
yadra make prompts/tisseria-security-catalog/feature.yadra.md --step t1
# Contrôle obligatoire :
#   grep -E 'runtime|build' ksl/services/**/*.project.ksl
#   → java + maven (pas kotlin/gradle)

yadra make prompts/tisseria-security-catalog/modules/catalog/module/feature.yadra.md --step t1
yadra make prompts/tisseria-security-catalog/modules/catalog/specs/catalog-format/feature.yadra.md --step t1
yadra make prompts/tisseria-security-catalog/modules/catalog/specs/catalog-publication/feature.yadra.md --step t1
```

T1+T2 : retirer `--step t1` sur les mêmes features.

## Lien IAM

Aucun KSL cross-repo. Bundles → `catalog-import` sur `tisseria-iam-service`.
