## Description

Memberships produit/tenant/personne. Strategies : Hexagonal, Validator, FluentCaseTest.


Modéliser la relation **personne ↔ client (tenant) ↔ produit** : une **membership** unique par triplet `(externalId, tenantId, productId)` avec un ou plusieurs **rôles** nommés. L’identifiant interne porté partout (Effective Access, JWT interne `user_id`, API, code collaborateur console) est **`membershipId`**, un code public **`MXX-X-XX`** (alphabet Crockford, sans I/L/O/U). **`externalId`** est le `sub` Cognito. Le **tenant** est l’identifiant technique (`tenantId`) au format **`TXX-X-XX`** pour les nouveaux clients ; **Customer** est le libellé console (MOD-01). Les identifiants historiques (`MXXX-XXXX-XXX`, `mbr-…`, `local`, `TXXX-XXXX-XXX`, `tnt-…`) restent acceptés.

Un même tenant logique peut apparaître dans **plusieurs produits** via des associations distinctes, **sans duplication ni fusion automatique** des enregistrements.

## Concepts

| Concept | Rôle |
|---------|------|
| Personne | Humain identifié par `externalId` (Cognito `sub`). Le document `membership` porte le nom d’usage, le prénom et le nom. L’e-mail et le téléphone restent dans Cognito. |
| Customer / Tenant | Client dans un espace produit |
| `membershipId` | Code collaborateur public `MXX-X-XX` (principal) |
| `tenantId` | Code client public `TXXX-XXXX-XXX` |
| `Membership` | Appartenance + rôles + état (actif, suspendu, retiré) |

## Opérations (API consommateur + lecture console)

- Lister / consulter memberships **dans le produit courant** uniquement (chemins par `membershipId`).
- Créer une membership avec `externalId` + `roles`.
- Activer, suspendre, retirer une membership.
- Affecter ou retirer des rôles **existants** compatibles délégation (détail dans `roles-governance`).
- Modifier le prénom, le nom et le téléphone de la personne. L’enregistrement réécrit le profil sur chaque siège du même `externalId`. Les sessions ne sont pas invalidées.
- Lire les sièges de cette personne, tous produits et tous clients. Cette lecture affiche les accès.
- La fiche identité affiche l'e-mail et, à défaut de numéro déjà connu, le téléphone lus dans Cognito à partir du `sub`. Cette lecture ne les écrit pas dans `membership`.
- Le sélecteur de la console ne propose que les produits où la personne a un siège actif. Il change de produit sans nouvelle connexion. Le même jeton part avec l'en-tête X-Tisseria-Product. IAM sert ce produit. Sans siège, l'appel est refusé et la session reste sur le produit précédent.
- Une nouvelle connexion oublie le produit et le client de la session précédente. Le contrôle d'entrée lit le produit de connexion et le client local.
- `phoneVerified` vaut `true` après confirmation du numéro, `false` quand le numéro est connu mais pas confirmé, et `null` sur les fiches déjà en base. Changer le numéro remet le drapeau à `false`. L’effacer le remet à `null`.

## Règles métier

- Retrait membership sur un produit : **n’affecte pas** les autres produits pour le même tenant.
- Suspension ou retrait : invalide droits du contexte concerné (outbox).
- **Protéger** le dernier propriétaire (OWNER) et le dernier administrateur interne pertinent : retrait interdit si cela laisserait le client sans gouvernance (**seuils exacts à clarifier** avec ROLE).
- Collection `membership`. Un document par `externalId`. `_id` est un ObjectId Mongo. Le profil est à la racine. Chaque entrée de `seats` porte `membershipId`, `productId`, `tenantId`, `roles`, `state` et `origin`. Index unique sur `externalId` et sur `seats.membershipId`. L’e-mail et le téléphone ne sont pas stockés.
- Accès humain : résolution **uniquement** par `productId` + `externalId` + `tenantId` ; pas de `userId` IAM séparé.
- Utilisateur sans membership active sur produit + tenant : refus du contexte d'accès (`403`). Un jeton Cognito valide ne fabrique pas de membership ni de rôle `OWNER`.

## Multitenancy et sécurité

- Toute requête porte `productId` ; filtrage systématique.
- Pas d’élévation de privilège par changement de `tenantId` sans nouvelle session (`session-lifecycle`).
- Gateway : après Cognito, jeton interne avec `sub` = `externalId` et `user_id` = `membershipId` lorsque la membership est connue.
- Passerelle : un jeton humain Cognito dont le client n'est pas celui de l'hôte est accepté sur `/api/**` seulement si la personne a un siège actif sur le produit de l'hôte pour le client du chemin. Le JWT interne est émis avec ce produit. Le chargement du contexte envoie `X-Tisseria-Product` égal à ce produit. Sans en-tête, IAM lit le claim `product_id` de ce jeton. Un JWT interne déjà émis pour un autre produit reste refusé sur `/tenants/**`.

## Cycle de vie membership (états)

```text
PENDING (invitation acceptée?) → ACTIVE → SUSPENDED → REMOVED
```

Transitions exactes et effets sur invitations — **aligner** avec `invitations-seat-quota`.

## Erreurs

- Membership dupliquée → conflit / idempotence selon opération.
- Retrait interdit (dernier owner) → 409 avec code stable.
- Tenant inconnu pour produit → 404.

## Transactions

Affectation rôles + journal + outbox dans une transaction lorsque plusieurs écritures couplées.

## Critères d’acceptation

MOD-01, MEM-02, AC-18, AC-19.

## Tests

- Même externalId, deux produits, tenants associés mais pas fusionnés.
- Suspension invalide contexte ; retrait produit A laisse produit B intact.
- Protection dernier propriétaire.

## Passerelle et routes produit

- Sur `/api/**`, le client actif vient de `X-Tisseria-Tenant-Id` vérifié, ou du seul siège actif sans en-tête.
- `GET /internal/v1/identities/resolve` renvoie `tenantId` quand une seule adhésion active existe sur le produit.
- Les routes métier du backend produit ne portent pas le client ; `tenant_id` et `user_id` sont signés dans le JWT interne.

## Références

`provisioning`, `roles-governance`, `invitations-seat-quota`, `access-invalidation-outbox`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.