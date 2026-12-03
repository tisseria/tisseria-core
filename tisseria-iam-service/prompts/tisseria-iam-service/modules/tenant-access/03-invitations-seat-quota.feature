## Description

Invitations consommateur et quota sièges. Strategies : Hexagonal, Validator, FluentCaseTest.


Gérer les **invitations** de collaborateurs initiées par le **produit consommateur** (MEM-01 CDC-ref) et faire respecter les **quotas de sièges** (`MAX_USERS` ou équivalent forfait) issus des droits commerciaux (`entitlement-resolution`).

La console Tisseria **consulte** l’état des invitations et associations ; elle ne déclenche pas les invitations ordinaires.

## Flux nominal — invitation

1. Consommateur authentifié demande invitation (email / identifiant, rôle(s) proposés, `tenantId`, `productId`).
2. IAM vérifie : membership appelant autorisée à inviter ; rôles dans périmètre délégation ; **quota sièges** non dépassé (actifs + invitations en attente — **règle comptage à clarifier** pour suspendus).
3. Crée invitation tokenisée avec expiration (**TTL invitation — à clarifier**).
4. Notification email/SMS : **plateforme AWS SES/SMS** (DCT) via port sortant — IAM n’implémente pas le moteur de notification complet si service externe ; émission d’intention de notification **à clarifier**.
5. Acceptation : crée ou lie `User`, crée membership ACTIVE avec rôles.

## Quotas (QUO-01 CDC-ref)

- Limite issue du **forfait version** épinglé sur l’abonnement + droits temporaires éventuels.
- Dépassement → refus avec code explicite ; **pas** de membership silencieuse.
- Le simulateur illustre un quota par plan ; **CDC** fait foi sur comptage suspendus — documenter le choix retenu dans KSL.

## États invitation

```text
PENDING → ACCEPTED | EXPIRED | REVOKED
```

## Idempotence

Renvoyer invitation même email + tenant : **à clarifier** (renouvelle token vs conflit).

## Sécurité

- Token invitation usage unique, lié produit/tenant.
- Pas d’invitation vers rôle OWNER sans politique renforcée (**à clarifier**).

## Effets secondaires

- Acceptation réussie → possible invalidation cache si rôles changent.
- Quota atteint → aucune invitation supplémentaire.

## Critères

MEM-01, MEM-02, QUO-01, AC-10.

## Tests

- Quota 3 : 3 actifs → 4e invitation refusée.
- Suspended user : compté ou non selon décision documentée.
- Intégration mock entitlement resolution.

## Références

`customer-membership`, `entitlement-resolution`, `roles-governance`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
