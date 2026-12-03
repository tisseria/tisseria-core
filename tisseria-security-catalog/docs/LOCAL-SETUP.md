# LOCAL-SETUP — tisseria-security-catalog

## Rôle du dépôt

Validation et publication de **bundles catalogue** (rôles, plans, options). Pas de base IAM ni Cognito ici.

## Outils

- Node ≥ 18 + Yadra 0.1.15
- JDK 21 + Maven 3.9+ (`mvn verify` à la racine du dépôt)

## Workspace Yadra

- `ksl/root.project.ksl` → `repo.path = ".."` (racine du dépôt : `pom.xml` + `src/`)
- `src/` — code Maven / Spring Boot

## Développement sans backend

1. Éditer `prompts/…/intention.md`
2. `yadra make … --dry-run --skip-llm`
3. Après T1 : inspecter schémas sous `ksl/`

## Test avec IAM

1. Publier un bundle dev (spec `catalog-publication`)
2. Pointer IAM `catalog-import` vers l’URL ou chemin local
3. Vérifier idempotence et versioning (points ouverts REVIEW IAM)

## Fixtures

Ne pas prendre les JSON du simulateur IAM comme contrat final — attendre `catalog-format` scellé.