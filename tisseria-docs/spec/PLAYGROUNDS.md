# Playgrounds

Un playground rejoue des fixtures. Il ne recalcule pas une règle d'autorisation et n'appelle aucun service.

Chaque scénario est un fichier JSON :

```json
{
  "name": "challenge-required",
  "request": { "method": "POST", "path": "/auth/login", "body": {} },
  "status": 200,
  "response": { "status": "CHALLENGE_REQUIRED" }
}
```

Le build valide `response` contre le schéma de l'opération dans le contrat consommateur, et `status` contre les réponses déclarées. L'horloge, si le scénario en a besoin, est un champ de la fixture, pas l'horloge de la machine. Les traces affichées (étapes, badges) sont de l'UI : elles ne font pas partie du contrat.

L'écran montre le nom du scénario, la requête, la réponse, un reset et un court texte. Badge `Simulation` permanent. Aucun jeton, mot de passe ou secret dans les fixtures. Navigation clavier et reset couverts par les tests.

`playground: false` tant que le dossier `fixtures` est absent. Un module ultérieur active le sien en déposant des fixtures valides, sans nouveau moteur.

## Première série

Auth (`modules/identity`), scénarios alignés sur les statuts du contrat :

| Scénario | Résultat attendu du contrat |
| --- | --- |
| Succès | `200`, `status=AUTHENTICATED` |
| Défi | `200`, `status=CHALLENGE_REQUIRED`, puis réponse au challenge |
| Défi expiré | `410` sur `POST /auth/login/challenges/{challengeId}/respond` |
| Identifiants refusés | `401` |
| Trop de tentatives | `429` |

Les corps restent des exemples conformes aux schémas `HumanLoginRequest`, `HumanLoginResponse` et `ChallengeRespondRequest`. Le champ de réponse du challenge contient exactement un de `newPassword`, `code`, `method`, comme le contrat. La session Cognito n'apparaît pas.

## Séries suivantes

Elles attendent des fixtures exportées des tests, pas une réécriture des règles.

| Module | Scénarios à couvrir quand les fixtures existent |
| --- | --- |
| `access` | Contexte actif ; permission absente ; permission restreinte avec une `reason` de l'énumération (`SUBSCRIPTION_EXPIRED`, `TRIAL_EXPIRED`, `OPTION_EXPIRED`, `PLAN_REQUIRED`, `OPTION_REQUIRED`) ; membership refusé `403` ; dépendance indisponible `503`. Une restriction ne crée pas de droit. |
| Gateway | Host `tisseria` vers le backend produit ; host `escalia` vers le sien ; mismatch produit `403` ; token invalide `401` ; host inconnu refusé. La validation locale du JWT ne devient pas un appel IAM dans la trace. |

La priorité entre plusieurs restrictions n'est pas inventée : la fixture porte la `reason` déjà produite par les tests. `validUntil` est recopié s'il est dans la réponse de test. Il n'est pas calculé par le playground.
