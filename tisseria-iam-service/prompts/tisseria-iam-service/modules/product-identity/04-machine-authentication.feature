## Description

Validation JWT machine Cognito, scopes techniques, séparation M2M / user. Strategies : Hexagonal, Validator, FluentCaseTest.

Côté **tisseria-iam-service**, valider et autoriser les appels **Machine-to-Machine** : JWT Cognito obtenus via OAuth2 **Client Credentials**, Resource Server `tisseria-iam`, scopes techniques.

## Ports

JwtValidationPort, ProductClientRegistryPort. Use case : ValidateMachineCall. Pas de logique OAuth client_credentials côté service (réservée à `tisseria-iam-lib`).

Cette spec **ne** génère **pas** le JAR consommateur (`tisseria-iam-lib`, repo séparé). Elle définit le **contrat serveur** : quels tokens machine sont acceptés, quels scopes ouvrent quelles opérations techniques, et l’interdiction de substituer un token machine à un contexte utilisateur.

## Concepts

| Terme | Sens |
|-------|------|
| Machine Access Token | Access Token Cognito (`token_use=access`) pour App Client **machine** ; **sans** Refresh Token |
| Scope technique | Ex. `tisseria-iam/authentication`, `provisioning`, `catalog.publish`, `session.manage` — **pas** de permission catalogue |
| Opération technique | Auth orchestration, provisioning, publish catalogue… sans se faire passer pour un user |
| Opération utilisateur | Nécessite User Access Token + résolution AccessContext |

## Scénario 1 — Contrôle d’un appel technique (annexe § scénario 1)

| Élément | Contenu |
|---------|---------|
| **Déclencheur** | Requête HTTP sur un endpoint technique IAM avec `Authorization: Bearer <machine>` |
| **Acteurs** | Consommateur (+ `tisseria-iam-lib` côté client), Cognito (déjà appelé), IAM Resource Server |
| **Préconditions** | Client ID machine enregistré (`product-registration`) ; scope requis déclaré pour la route |
| **Ordre (IAM)** | 1) Valider signature JWKS 2) `iss`, `exp`, `token_use=access` 3) `client_id` ∈ clients machine connus → `productCode` 4) Scope présent parmi autorités 5) Exécuter use case technique **sans** résoudre membership utilisateur |
| **Sync** | Toute la chaîne de validation est synchrone |
| **Résultat** | 2xx métier ou erreur métier explicite |
| **Échecs** | Signature/`iss`/`exp` invalides → 401 ; `client_id` inconnu → 401 ; scope manquant → 403 ; tentative d’utiliser un token machine sur route **user-only** → 403 |

## Scénario 2 — Séparation machine / humain

| Élément | Contenu |
|---------|---------|
| **Règle** | Un Machine Access Token **ne doit jamais** se substituer implicitement à un User Access Token |
| **Contrôle** | Routes AccessContext / opérations au nom d’un user exigent client **humain** (et preuves user) ; routes tech exigent client **machine** + scope |
| **Illustration** | Zip Java (`JwtSecurity`) : `/access-context` → human client_id ; `/auth/**` → machine + `SCOPE_tisseria-iam/authentication` — **exemple**, pas OpenAPI figée |

## Acquisition / renouvellement (côté lib — hors code ici)

Documenter pour les consommateurs (voir repo `tisseria-iam-lib`) :

- Grant `client_credentials` ; cache local du token jusqu’à `expires_in` ; nouvel appel token endpoint si expiré.
- Pas de Refresh Token machine.
- Secrets via Vault / config serveur uniquement.

## Hors périmètre

- Implémentation `@EnableTisseriaM2MClient` (repo lib).
- Challenges MFA, Gateway, Terraform.
- Droits métier utilisateur.

## Critères

Annexe Cognito scénarios 1 et 8 (validation) ; CDC § composants IAM Lib / AUTH ; AC-05 (pas de rôles dans JWT).

## Références

`product-registration`, `authentication-context`, `provisioning` ; `docs/cognito-integration-guide.md` ; Annexe Cognito v1.0

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
