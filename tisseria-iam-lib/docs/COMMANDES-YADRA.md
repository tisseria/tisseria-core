# COMMANDES-YADRA — tisseria-iam-lib

Workspace autonome — artefact **Maven** / **Java 25** / **Spring Boot 4.2** (M2M only).

## Enregistrement

```bash
yadra project add tisseria-iam-lib \
  --ksl-project-home /Users/mac/IdeaProjects/tisseria/tisseria/tisseria-iam-lib/ksl \
  --project-home /Users/mac/IdeaProjects/tisseria/tisseria/tisseria-iam-lib/lib \
  --no-current

yadra project use tisseria-iam-lib
eval "$(yadra project export)"
```

## Dry-run

```bash
cd /Users/mac/IdeaProjects/tisseria/tisseria/tisseria-iam-lib
yadra make prompts/ --dry-run --skip-llm --format json --no-gate
```

## Make — Vague B (T1 puis T1+T2)

Après suppression des anciens `ksl/` et scellement stack dans les intentions.

```bash
yadra project use tisseria-iam-lib
eval "$(yadra project export)"
cd /Users/mac/IdeaProjects/tisseria/tisseria/tisseria-iam-lib

# --- B0–B3 T1 ---
yadra make prompts/platform-root/feature.yadra.md --step t1
yadra make prompts/tisseria-iam-lib/feature.yadra.md --step t1
yadra make prompts/tisseria-iam-lib/modules/m2m-client/module/feature.yadra.md --step t1
yadra make prompts/tisseria-iam-lib/modules/m2m-client/specs/m2m-oauth-client/feature.yadra.md --step t1

# --- T1+T2 (code sous lib/) ---
yadra make prompts/platform-root/feature.yadra.md
yadra make prompts/tisseria-iam-lib/feature.yadra.md
yadra make prompts/tisseria-iam-lib/modules/m2m-client/module/feature.yadra.md
yadra make prompts/tisseria-iam-lib/modules/m2m-client/specs/m2m-oauth-client/feature.yadra.md
```

Vérifier dans le KSL généré : `runtime = "java"`, `build = "maven"` — pas kotlin/gradle.

## Lien IAM

Contrat serveur : `tisseria-iam-service` → `machine-authentication`. Aucun KSL cross-repo.
