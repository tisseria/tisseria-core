## Description

Sessions IAM, changement tenant, révocation. Strategies : Hexagonal, FluentCaseTest.


Gérer le **cycle de vie lié à l’authentification Cognito** et au **contexte d’accès** (changement de tenant, renouvellement, déconnexion) **sans** dupliquer Cognito dans Mongo.

**Cognito** = source de vérité des sessions d’authentification.  
**IAM** = vérification membership / droits et **invalidation** des caches AccessContext.  
**Pas** de collection métier `sessions` Mongo (AUTH-02, Annexe).

Les identifiants techniques Cognito (`sid`, refresh token handles, etc.) restent **infrastructure** — ils ne contaminent pas le modèle métier AccessContext.

## Scénario — Changer de client / tenant (CDC scénario 09)

| Élément | Contenu |
|---------|---------|
| **Déclencheur** | Utilisateur sélectionne un autre tenant (ex. T002 → T003) |
| **Acteurs** | BFF/UI, backend produit, IAM, cache produit, Kafka |
| **Préconditions** | JWT Cognito utilisateur encore valide ; membership possible sur le nouveau tenant |
| **Ordre** | 1) UI envoie JWT + nouveau `tenantId` 2) Backend / IAM : si cache MISS pour ce tenant → GET AccessContext 3) IAM vérifie membership **du nouveau** tenant (même JWT possible — **pas** de nouveau JWT contextualisé Tisseria) 4) Droits T003 uniquement 5) UI efface le contexte précédent affiché |
| **Async** | Aucune obligatoire pour le switch ; invalidation Kafka seulement si droits mutés ailleurs |
| **Résultat** | Contexte limité au tenant courant (AC-05) |
| **Échecs** | Membership absente → 403 ; IAM indisponible + cache absent → refus (pas de droits inventés) |

## Scénario — Renouvellement (Annexe)

| Élément | Contenu |
|---------|---------|
| **Déclencheur** | Access Token proche expiration / expiré |
| **Ordre** | BFF → Cognito Refresh Token → nouveaux tokens ; requêtes suivantes utilisent le nouveau JWT ; rechargement AccessContext si nécessaire (ex. clé `jti` proposée — **à formaliser**) |
| **Note** | TTL cache précédent borné par l’ancien token / `validUntil` |

## Scénario — Logout / révocation

| Élément | Contenu |
|---------|---------|
| **Déclencheur** | Déconnexion utilisateur |
| **Ordre** | 1) Révoquer refresh / session côté Cognito 2) Confirmation 3) Marqueur + **invalidation** caches via outbox/Kafka (propagation exacte **à formaliser**) |
| **Attention** | Un JWT signé peut rester valide hors ligne jusqu’à `exp` : contrôle de révocation technique **distinct** du cache permissions — marqueur / preuve **à formaliser** (ne pas inventer) |

## Hors périmètre

- Menu « Sessions », suivi de présence (AUTH-02).
- Challenges MFA détaillés.
- Session Events Kafka (interdit).

## Points ouverts

- Coexistence de plusieurs sessions Cognito.
- Déconnexion globale multi-produits.
- Schéma marqueur de révocation hors ligne.

## Critères

AUTH-02, SEQ-10/11 (réf. CDC), AC-09 ; Annexe « Renouvellement et fin de session ».

## Références

`authentication-context`, `access-context`, `access-invalidation-outbox`, `customer-membership`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
