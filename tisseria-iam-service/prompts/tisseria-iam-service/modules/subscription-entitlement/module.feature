## Description

Le module **subscription-entitlement** porte la **composition commerciale** côté IAM : forfaits versionnés par produit, abonnements clients (sans facturation), essais et options, **résolution des droits commerciaux** effectifs, et **surveillance des expirations** (DCT §04).

Les **paiements** et l’éligibilité métier restent du **consommateur** avant appel IAM (SUB-02).

## Ordre de travail

1. `01-plan-versioning.feature` — après product-identity/03-catalog-import.feature
2. `02-subscription-lifecycle.feature` — après 01-plan-versioning.feature + tenant-access/01-customer-membership.feature
3. `03-trials-options.feature` — après 02-subscription-lifecycle.feature
4. `04-entitlement-resolution.feature` — après 03-trials-options.feature
5. `05-expiry-watcher.feature` — après 04-entitlement-resolution.feature ; outbox effective-access

Travailler **`module.feature` d’abord**, puis les fichiers dans cet ordre.

## Specs

| Spec | Rôle |
|------|------|
| `plan-versioning` | Forfaits + versions immuables, composition depuis features catalogue |
| `subscription-lifecycle` | Abonnement client ↔ forfait version, changements API idempotents |
| `trials-options` | Essais, demandes PENDING, annulation commerciale |
| `entitlement-resolution` | Droits effectifs agrégés, quotas (MAX_USERS, etc.) |
| `expiry-watcher` | Watcher expirations → statuts + outbox |


## Invariants transverses

- Fin de période **exclusive** (cohérent simulateur + CDC).
- Console **lecture seule** sur abonnements.
- Changement abonnement : consommateur initie → IAM valide et applique **idempotemment** + invalide contextes.

## Références

CDC PLAN, SUB, TRIAL, ENT ; DCT watcher + outbox.

## Stack

| Élément | Valeur |
|---------|--------|
| Langage | **Java 25** (LTS) |
| Framework | **Spring Boot 4.2** (BOM 4.2.x) |
| Build | **Maven** |
| Forme | Hexagone dans le monolithe IAM |

**Interdit :** Kotlin, Gradle, multi-runtime.
