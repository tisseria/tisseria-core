## Description

Provisioning REG (user, tenant, membership, rôle, abonnement) via M2M. Strategies : Hexagonal, Validator, FluentCaseTest.


Le **produit consommateur** déclenche le **provisionnement** d’un compte dans l’espace produit : création coordonnée de l’identité (Cognito + user IAM), du **client (tenant)**, de la **membership**, du **rôle initial** et de l’**abonnement configuré** (REG-01–03, CDC v1.0 scénario inscription).

**Aucun** bouton « Créer un client » côté console Tisseria (REG-03). Une **invitation** ne crée **pas** de tenant.

L’appel est une **opération technique** : Bearer **Machine Access Token** + scope `tisseria-iam/provisioning` (`machine-authentication`). Ce n’est **pas** un User Access Token.

## Scénario — Inscription / provisioning (CDC scénario REG)

| Élément | Contenu |
|---------|---------|
| **Déclencheur** | Inscription personnelle côté produit (ex. Marie sur Escalia) |
| **Acteurs** | Produit, IAM, Cognito |
| **Préconditions** | Produit enregistré ; forfait / rôle initial configurables ; client machine autorisé |
| **Ordre** | 1) Produit appelle IAM provisionner (**M2M**) 2) IAM crée / vérifie identité Cognito (orchestration SDK — **détails challenge hors passe**) 3) Création atomique : user IAM, tenant, membership, rôle initial, abonnement selon offre demandée 4) Réponse `userId` + `tenantId` 5) Produit crée compte métier local 6) Confirmation ; compte disponible |
| **Sync** | Étapes 1–4 synchrones dans la transaction IAM ; compte métier produit ensuite |
| **Résultat** | Pas d’accès incomplet ; client visible dans l’espace produit ; `tenantId` au format `TXXX-XXXX-XXX` et `membershipId` au format `MXXX-XXXX-XXX` |
| **Échecs** | Rollback transaction si échec partiel IAM ; reprise **idempotente** même référence sans doublon ; compte Cognito existant → exige **preuve de contrôle** (ne pas inventer le protocole exact) |

## Collaboration modules (ports)

| Responsabilité | Spec / module |
|----------------|---------------|
| Tenant + user + membership de base | Cette spec + ports vers `customer-membership` / domaine partagé |
| Rôle initial | Catalogue / `roles-governance` (rôle existant, pas création libre) |
| Abonnement initial | Port vers `subscription-lifecycle` / `plan-versioning` |
| Invitation seule | `invitations-seat-quota` — **ne** crée **pas** de tenant |

Ne pas embarquer le paiement ; le produit fournit la référence d’offre déjà autorisée métier.

## Idempotence

Même clé / référence consommateur → même `tenantId` / `userId` sans doublon (REG).

## Multiproduit

Provisionnement **par produit** ; associations distinctes (MOD-01).

## Hors périmètre

- Parcours MFA / challenges Cognito détaillés.
- Paiement, facturation.
- Bouton console « Créer un client ».

## Critères

REG-01–03, AC-01.

## Références

`product-registration`, `machine-authentication`, `customer-membership`, `roles-governance`, `subscription-lifecycle`, Annexe (provisioning / self-registration désactivée côté Cognito public)

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
