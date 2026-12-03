# Intention — projet tisseria-iam-lib

## Description

Projet KSL de la bibliothèque d’intégration M2M Tisseria. Livrable : JAR **Maven** / **Java 25** / **Spring Boot 4.2**, consommable par Escalia et autres produits.

## Périmètre

- Activation explicite `@EnableTisseriaM2MClient`
- Configuration Spring OAuth2 Client (`client_credentials`)
- Cache / réutilisation du Machine Access Token jusqu’à expiration
- `RestClient` HTTPS dédié avec injection Bearer machine
- Propriétés typées (tokenUri, clientId, secret, scopes, baseUrl IAM)

## Hors périmètre

- Validation JWT Resource Server (côté app hôte / IAM)
- Calcul AccessContext, memberships, rôles
- SDK Cognito Identity Provider (humain) — hors M2M lib
- Terraform, Gateway
