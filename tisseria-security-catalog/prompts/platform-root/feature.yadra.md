kind: KSL
IsNew: true
related_specs: []

ksl_levels: [root]

output_paths:
  root: root.project.ksl

## ksl_shape

Root **minimal** — voir `../ksl-levels-convention.md`. Pas de `usecases` au niveau root.
`stack` scellé : **Java 25**, **Maven**, **Spring Boot 4.2** — **jamais** kotlin/gradle.

## description

Monorepo specs **tisseria-security-catalog** : validateurs, artefacts JSON, pipeline publication. `repo.path` pointe vers le répertoire de code/outillage (pas un microservice catalogue).