# Convention niveaux KSL — tisseria-iam-lib

Workspace Yadra autonome : artefact Maven **bibliothèque**, pas un service déployable.

| Niveau | Contenu |
|--------|---------|
| root | `root.project.ksl` — meta, repo.path → `../lib`, stack Java/Maven |
| project | projet KSL bibliothèque |
| module | frontière M2M client (sans use cases métier IAM) |
| spec | use cases lib : auto-config, token client_credentials, RestClient |

Pas de cross-KSL avec `tisseria-iam-service` : contrat = HTTP + scopes documentés côté IAM.