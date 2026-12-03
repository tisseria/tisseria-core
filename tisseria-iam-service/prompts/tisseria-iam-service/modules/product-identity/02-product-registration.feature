## Description

Enregistrement produits + config IdP. Port Cognito config (lecture). Strategies : Hexagonal, Validator, FluentCaseTest.


Enregistrer et maintenir les **produits consommateurs** (Escalia, DocFlow, …) dans IAM : `productCode`, métadonnées, et **configuration Cognito** conforme à l’annexe v1.0.

**Modèle Cognito (figé)** :

- **Un User Pool par environnement** (pas un pool par produit).
- **App Clients distincts** : client **humain** et client **machine** par produit / application.
- Le **Client ID** (humain ou machine) enregistre le lien vers le `productCode` ; il identifie l’application OAuth, **pas** un utilisateur ni un tenant.
- Client Secret machine (et humain si applicable) : références **Vault**, jamais en clair dans Mongo.
- Resource Server Cognito `tisseria-iam` et scopes techniques associés au produit.
- **Aucun** Cognito Group pour les autorisations métier.

Chaque espace produit console est isolé (ADM-03) : pas de vue clients globale croisée.

## Scénario — enregistrer un produit (nominal)

| Élément | Contenu |
|---------|---------|
| **Déclencheur** | Décision Tisseria d’intégrer un nouveau produit (opérateur PRODUCT_ADMIN) |
| **Acteurs** | Console / opérateur, IAM, Vault, Cognito (pré-provisionné hors Terraform ici) |
| **Préconditions** | User Pool de l’environnement existant ; App Clients créés côté AWS ; secrets disponibles Vault |
| **Ordre** | 1) Saisir `productCode` + libellé 2) Associer Client ID humain + Client ID machine + issuer / JWKS / région 3) Déclarer scopes machine autorisés pour ce produit 4) Lier pipelines Security Catalog 5) Activer APIs consommateur **après** catalogue importé et rôles de base |
| **Résultat** | Produit enregistré ; appels avec `client_id` inconnu refusés |
| **Échecs** | Client ID déjà lié à un autre produit → conflit ; secret manquant → activation bloquée |

## Invariants

- `productCode` unique et stable (convention topics Kafka minuscules — **à clarifier** si codes mixtes).
- Un produit non enregistré ne reçoit ni import catalogue ni appels authentifiés.
- Désactivation produit → invalidation contextes (`AccessContextInvalidated`).
- Identification runtime du produit = **lookup Client ID → productCode** (humain ou machine selon token).

## Hors périmètre

Création des permissions métier (Security Catalog) ; forfaits ; création physique des ressources Cognito (Terraform / `tisseria-tf` — reporté).

## Critères

INT-01/02, ADM-03, AC-17/18 (CDC v1.0).

## Références

Annexe Cognito § architecture AWS ; `bootstrap`, `catalog-import`, `machine-authentication`, `authentication-context`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
