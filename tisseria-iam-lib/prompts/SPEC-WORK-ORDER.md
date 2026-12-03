# Ordre de matérialisation — tisseria-iam-lib

| # | Dossier | Sortie |
|---|---------|--------|
| 1 | `prompts/platform-root/` | `ksl/root.project.ksl` |
| 2 | `prompts/tisseria-iam-lib/` | `tisseria-iam-lib.project.ksl` |
| 3 | `…/modules/m2m-client/module/` | `m2m-client.module.ksl` |
| 4 | `…/specs/m2m-oauth-client/` | `m2m-oauth-client.spec.ksl` |

**Prérequis métier :** contrat serveur IAM `machine-authentication` + URLs / scopes connus (Annexe Cognito).

**Interdit :** API REST propre, base de données, logique AccessContext / membership.