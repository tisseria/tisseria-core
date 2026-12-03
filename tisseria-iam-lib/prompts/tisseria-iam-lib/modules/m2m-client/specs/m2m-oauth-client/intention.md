# Intention — m2m-oauth-client

## Description

Implémenter le client M2M activé par **`@EnableTisseriaM2MClient`** : import de configuration Spring uniquement, grant **`client_credentials`**, réutilisation du Machine Access Token jusqu’à expiration, injection Bearer sur un **RestClient HTTPS** borné à `baseUrl` IAM.

S’appuyer sur **Spring Security OAuth2 Client** — **ne pas** réimplémenter OAuth2.

## Scénario — Obtenir et utiliser un token machine (Annexe §1)

| Élément | Contenu |
|---------|---------|
| **Déclencheur** | Appel technique vers IAM depuis un backend/BFF annoté |
| **Acteurs** | Application hôte, lib, Cognito token endpoint, IAM |
| **Préconditions** | Properties : `tokenUri`, `clientId`, `clientSecret`, `scopes`, `baseUrl` HTTPS ; secrets hors repo |
| **Ordre** | 1) `getClient(registrationId)` 2) Si token absent/expiré → POST Cognito token 3) Cognito renvoie Access Token + `expires_in` (**pas** de Refresh Token) 4) Cache local 5) Requête IAM avec Bearer 6) Réponse API |
| **Résultat** | Appel technique authentifié |
| **Échecs** | Config absente → fail-fast ; non-HTTPS / host hors baseUrl → refus ; auth Cognito échouée → erreur explicite |

## Règles de sécurité

- Ne jamais exposer le RestClient M2M à une URL fournie par un utilisateur final.
- Timeouts, TLS, pas de redirections aveugles (production).
- `toString` / logs : **pas** de secret ni token.
- **Ne jamais** utiliser cet interceptor pour des appels qui exigent un User Access Token.

## Activation

```text
@EnableTisseriaM2MClient  →  Import(M2mConfiguration)
```

Une annotation = opt-in explicite ; pas d’auto-config surprise sur tout le classpath sans annotation (comportement exact Spring Boot **à formaliser** sans élargir le périmètre).

## Hors périmètre

- Resource Server JWT validation
- AccessContext, provisioning métier
- Challenges Cognito humains
- Exemples zip = non contractuels

## Critères

CDC composant IAM Lib ; Annexe Cognito scénario 1 et § lib.

## Références

`tisseria-iam-service` / `machine-authentication` ; zip Java (illustration)
