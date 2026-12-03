## Description

Résolution droits commerciaux et quotas exposés. Strategies : Hexagonal, FluentCaseTest.


**Consolider** les droits commerciaux effectifs d’un client pour un produit : union des features du **forfait version épinglée** et des **trials/options actifs** (non expirés, non rejetés), en appliquant **restrictions** explicites si le métier en définit.

Vue **lecture seule** pour console « Droits commerciaux » (ENT-02) : source, période, limites, état.

## Algorithme (aligné simulateur, non normatif pour fixtures)

Pour abonnement `s` :

1. Résoudre plan = `(product, planName, version)`.
2. `commercialFeatures = plan.features ∪ activeTrials.features`.
3. Exposer avec métadonnées (origine forfait vs trial, dates fin exclusive).

**Politique cumul** de quotas ou features multiples trials : **non scellée** — ne pas additionner automatiquement des limites sans règle explicite ultérieure.

## Quotas

| Limite | Où portée | Note |
|--------|-----------|------|
| `MAX_USERS` | IAM compte membres actifs (+ invitations ? — voir tenant-access) | |
| `MAX_OCR_DOCUMENTS` | IAM porte **plafond** ; consommation comptée par **service OCR** produit | Permission OCR **ne garantit pas** quota disponible (ACL-03) |
| Autres | Via catalogue / forfait | |

Ne **pas** implémenter logique métier OCR dans ce module — seulement retourner plafonds et laisser produit gérer réservations atomiques.

## Diagnostic vs entitlement

- Le **simulateur** mélange rôles + commercial dans `diagnose` ; cette spec fournit la **partie commerciale** à `access-context`.
- Restrictions explicites (suspension tenant, etc.) **primer** sur droits commerciaux.

## API

- GET droits consolidés par `(productId, tenantId)` pour console et consommateurs internes.
- Pas de mutation directe via cette surface.

## Critères

ENT-01/02, ACL-03, AC-13–15.

## Tests

- Starter sans OCR commercial + trial OCR actif → OCR dans rights.
- Expiration trial → feature retirée même si watcher en retard au test d’accès.
- MAX_USERS enforcement délégué à invitations spec.

## Références

`plan-versioning`, `trials-options`, `invitations-seat-quota`, `access-context`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
