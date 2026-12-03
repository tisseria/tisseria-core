## Description

AccessContext REST JSON après JWT Cognito user ; diagnostic ACL. Strategies : Hexagonal, Validator, FluentCaseTest.


Calculer et exposer l’**AccessContext** pour un utilisateur authentifié Cognito sur un `(productId, tenantId)` : permissions **attribuées**, **effectives**, **restreintes** (diagnostic), limites commerciales, `validUntil`.

Servi en **REST JSON** après validation du **User Access Token** Cognito. IAM **n’émet pas** de JWT. Kafka **ne transporte pas** l’AccessContext.

**Refus par défaut** : doute → pas de permissions effectives inventées.

## Formule (CDC ACL / simulateur informatif)

1. **Attribuées** = union permissions des rôles du membership valide (catalogue courant).
2. **Droits commerciaux** = features actives (`entitlement-resolution`).
3. Pour chaque permission catalogue :
   - `commercial: false` + attribuée → **effective** (sous contrôles).
   - `commercial: true` + attribuée + `featureCode` actif → **effective**.
   - sinon → **restricted** + raison (`FEATURE_NOT_SUBSCRIBED`, `TRIAL_EXPIRED`, `ROLE_MISSING`…).
4. Changement commercial **ne modifie pas** les rôles stockés.

## Scénario — Premier appel métier / cache MISS (CDC §08 / Annexe scénario 3)

| Élément | Contenu |
|---------|---------|
| **Déclencheur** | Backend produit reçoit requête métier (ex. POST /leases) avec JWT user + tenant |
| **Acteurs** | Backend produit, cache produit, IAM, Cognito (JWKS déjà utilisé) |
| **Préconditions** | JWT user valide ; produit/tenant connus |
| **Ordre** | 1) Valider JWT Cognito 2) Consulter cache local AccessContext 3) MISS → GET AccessContext IAM (Bearer **user**) 4) IAM résout membership, rôles, entitlements 5) Réponse JSON + `validUntil` 6) Produit **alimente cache** synchrone 7) Contrôle permission + règle métier |
| **Sync** | Validation, GET IAM, écriture cache, contrôle = synchrones |
| **Résultat** | Autorisation ou refus métier |
| **Échecs** | JWT invalide → 401 ; membership absente → 403 ; IAM down + pas de cache frais → refus (pas de droits inventés) |

## Contrôles sécurité (avant calcul)

- JWT Cognito : signature, `iss`, `exp`, `token_use`, `client_id` **humain** → `productCode`.
- Membership active pour `userId` + `tenantId` + produit.
- Produit actif.
- Preuve technique additionnelle éventuelle (**à formaliser** — ne pas inventer).

## Réponse structurée (conceptuel)

- `userId`, `tenantId`, `productId`, `membershipId`
- `assignedPermissions[]`, `effectivePermissions[]`, `restrictedPermissions[]` + `reasons[]`
- `commercialFeatures[]`, `limits`, `validUntil`, `catalogVersion`
- **Pas** de `sessionId` métier obligatoire ; corrélation technique optionnelle hors modèle domaine

## Diagnostic console

- Admin habilité uniquement ; **jamais** lecture du cache distant consommateur (CACHE-05).

## Hors périmètre

Autorisation sur **ressource métier** (bail, document) — produit. Gateway.

## Critères

ACL-01/04, AC-05/06/07/13/14 ; CACHE-01/02.

## Références

`entitlement-resolution`, `roles-governance`, `customer-membership`, `authentication-context`, `cache-contract`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
