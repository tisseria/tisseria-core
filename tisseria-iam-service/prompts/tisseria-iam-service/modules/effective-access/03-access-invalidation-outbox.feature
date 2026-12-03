## Description

Outbox Mongo + publisher Kafka AccessContextInvalidated. Strategies : Hexagonal, FluentCaseTest, integration messaging adaptor.


Implémenter la publication fiable de **`AccessContextInvalidated`**, **unique** événement d’intégration IAM en V1 (DCT §04, CDC CACHE-03, Annexe scénario 5). Pattern **transactional outbox** MongoDB : écriture métier + outbox dans **une** transaction ; publisher interne → Kafka ; **at-least-once** — consommateurs **idempotents**.

**Kafka transporte uniquement l’invalidation**, jamais un nouvel AccessContext (rechargement = REST synchrone côté consommateur).

**Interdit :** CRUD générique, Session Events, Security Catalog Events, payload de permissions effectives.

## Déclencheurs (liste DCT)

| Domaine | Exemples |
|---------|----------|
| User / Tenant / Product | Suspension, désactivation |
| Membership | Retrait, changement rôles |
| Rôle / Permission | Modification catalogue importée, changement composition rôle |
| Subscription / Trial / Entitlement | Changement offre, trial approuvé/expiré/annulé |

Couvrir **tous** les contextes `(productId, tenantId[, userId])` impactés — fan-out si changement au niveau tenant entier.

## Payload événement (contrat conceptuel)

Champs minimaux (**versionnés** — `contractVersion`) :

- `eventType` = `AccessContextInvalidated`
- `productId`, `tenantId`, `userId` (optionnel si invalidation tenant-wide)
- `occurredAt` (UTC)
- `correlationId`
- `invalidationId` (idempotence côté consumer)
- `reason` code stable (ex. `ROLE_CHANGED`, `CATALOG_IMPORTED`)
- `contractVersion`

**À clarifier :** schéma JSON exact, politique rétrocompatibilité.

## Kafka (DCT)

- Topic : `tisseria.<environment>.iam.<product>.events`  
  Ex. `tisseria.dev.iam.escalia.events`, `tisseria.prod.iam.docflow.events`
- Minuscules, segments point séparés ; **un topic** par producteur + produit + environnement.
- ACL Kafka par produit / environnement.

## Publisher

- Relit outbox non publié ; envoie ; marque `publishedAt` après confirmation broker.
- Panne broker : messages **restent** en outbox ; retry.
- **Pas** exactly-once vers Kafka (DCT explicite).

## Coordination modules

Toute spec amont qui mute accès doit utiliser **port outbox** ou service domaine partagé — éviter duplication règles fan-out.

## Tests

- Transaction rollback annule outbox.
- Double publish consommateur idempotent.
- Topic naming tests par env/produit.

## Critères

CACHE-03, AC-08, AC-16, DCT §04.

## Références

`catalog-import`, `customer-membership`, `expiry-watcher`, `cache-contract`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
