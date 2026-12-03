## Description

Orchestration auth Cognito (client humain) + validation JWT user ; aucun JWT IAM. Strategies : Hexagonal, Validator, FluentCaseTest.


Orchestrer la **connexion utilisateur** et la préparation du **contexte produit/tenant** en s’appuyant sur **Cognito comme seul émetteur de JWT**. IAM **n’émet aucun JWT propriétaire** (CDC v1.0 AUTH-01).

- Le **BFF / produit** conserve les tokens Cognito **côté serveur**.
- IAM orchestre l’authentification native (SDK Cognito, client **humain**) lorsque le BFF appelle les endpoints techniques avec un **Machine Access Token** (`machine-authentication`).
- Les **droits** (AccessContext) sont résolus **séparément** via `access-context` (REST JSON), pas dans le JWT.

## Responsabilités

| Cognito | IAM | Produit / BFF |
|---------|-----|---------------|
| User Pool env, credentials, MFA TOTP DEV | Lien `sub` → `userId` ; produit via `client_id` | Conserve tokens serveur |
| Access / ID / Refresh utilisateur | Liste tenants (memberships) pour choix UI | Envoie JWT + `tenantId` aux backends |
| Sessions auth | **Pas** de collection Mongo sessions | Cache AccessContext local |

**Interdit dans le JWT :** rôles, permissions, quotas, liste tenants.

## Scénario — Connexion (CDC scénario 08 / Annexe scénario 2)

| Élément | Contenu |
|---------|---------|
| **Déclencheur** | Utilisateur se connecte via BFF produit |
| **Acteurs** | BFF, IAM, Cognito, backend produit |
| **Préconditions** | Produit enregistré ; clients humain + machine ; memberships possibles après provisioning |
| **Ordre** | 1) BFF obtient Bearer **machine** (lib) 2) BFF appelle IAM « authentifier » (scope `tisseria-iam/authentication`) 3) IAM orchestre SDK Cognito avec **Client ID humain** (+ `SECRET_HASH` si requis) 4) Cognito renvoie tokens utilisateur 5) BFF conserve tokens 6) Avec Access Token + tenant choisi → résolution **AccessContext** (`access-context`) si nécessaire |
| **Sync** | Toute la chaîne auth + AccessContext est synchrone |
| **Résultat** | Tokens Cognito côté BFF ; contexte JSON IAM si demandé |
| **Échecs** | Credentials invalides → refus Cognito/IAM ; machine token manquant/scope → 401/403 ; Cognito down → 503 distinct |

**Hors périmètre cette passe :** détails challenges MFA, NEW_PASSWORD, récupération mot de passe (reportés / à formaliser plus tard).

## Validation JWT utilisateur (backends)

Avant tout AccessContext ou contrôle métier :

1. Signature JWKS, `iss`, `exp`, `token_use=access`.
2. `client_id` = App Client **humain** enregistré → `productCode`.
3. Résoudre `userId` via `sub` (infrastructure → domaine).
4. Le `tenantId` demandé **n’est pas** une preuve d’accès : vérifier membership active.

## Configuration AWS (figée / ouverte)

| Figé | Ouvert |
|------|--------|
| Un User Pool / environnement | Preuve technique additionnelle AccessContext (`jti`…) |
| Clients humain ≠ machine | Coexistence multi-sessions |
| MFA facultatif ; TOTP DEV | Email/SMS MFA, fédération |

## Matérialisation

- **T1** : après `provisioning` / `machine-authentication` ; port lecture memberships.
- **T2** : après T2 `customer-membership` (minimum).

## Critères

AUTH-01, AC-05 ; Annexe Cognito scénarios 2–3.

## Références

`product-registration`, `machine-authentication`, `customer-membership`, `access-context`, `session-lifecycle`, `docs/cognito-integration-guide.md`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
