package com.tisseria.iam.domain.service

import com.tisseria.iam.domain.model.AccessContext
import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.EntitlementKind
import com.tisseria.iam.domain.model.EntitlementSource
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.RestrictedPermission
import com.tisseria.iam.domain.model.RestrictionReason
import com.tisseria.iam.domain.model.TenantEntitlement
import java.time.Duration
import java.time.Instant

/**
 * Calculateur pur d'autorisations effectives : aucune dépendance Spring ni I/O.
 */
class EffectiveAccessCalculator {

  fun calculate(
    membership: ActiveMembership,
    roleGrantedPermissions: Set<String>,
    catalog: ProductPermissionCatalog,
    entitlements: List<TenantEntitlement>,
    now: Instant,
    defaultTtl: Duration,
    upperBound: Instant? = null,
  ): AccessContext {
    val normalizedPermissions =
      roleGrantedPermissions
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSortedSet()

    val effective = mutableListOf<String>()
    val restricted = mutableListOf<RestrictedPermission>()
    val transitions = mutableListOf<Instant>()

    for (permission in normalizedPermissions) {
      val rule = catalog.rulesByPermission[permission]
      if (rule == null || !rule.isCommercial) {
        effective += permission
        continue
      }

      val requiredCodes = rule.requiredEntitlements.map { it.code }.toSet()
      val applicable = entitlements.filter { it.code in requiredCodes }

      for (right in applicable) {
        if (right.isActiveAt(now) && right.endsAt != null && right.endsAt.isAfter(now)) {
          transitions += right.endsAt
        }
        if (right.isFutureAt(now) && right.startsAt.isAfter(now)) {
          transitions += right.startsAt
        }
      }

      if (applicable.any { it.isActiveAt(now) }) {
        effective += permission
      } else {
        restricted += resolveRestriction(permission, rule.requiredEntitlements, applicable, now)
      }
    }

    val candidates = buildList {
      add(now.plus(defaultTtl))
      addAll(transitions)
      if (upperBound != null) {
        add(upperBound)
      }
    }
    val validUntil = candidates.min()

    return AccessContext(
      productId = membership.productId.trim().lowercase(),
      tenantId = membership.tenantId.trim(),
      userId = membership.userId.trim(),
      membershipId = membership.membershipId.trim(),
      roles = membership.roles.map { it.trim() }.filter { it.isNotEmpty() }.sorted().distinct(),
      effectivePermissions = effective,
      restrictedPermissions = restricted,
      validUntil = validUntil,
    )
  }

  private fun resolveRestriction(
    permission: String,
    requirements: Set<com.tisseria.iam.domain.model.EntitlementRequirement>,
    applicable: List<TenantEntitlement>,
    now: Instant,
  ): RestrictedPermission {
    val expired = applicable.filter { it.isExpiredAt(now) }
    if (expired.isNotEmpty()) {
      val chosen =
        expired.maxWith(
          compareBy<TenantEntitlement> { it.endsAt!! }
            .thenComparator { a, b -> reasonForExpired(b.source).name.compareTo(reasonForExpired(a.source).name) },
        )
      return RestrictedPermission(
        permission = permission,
        reason = reasonForExpired(chosen.source),
        expiredAt = chosen.endsAt,
      )
    }

    val reason =
      if (requirements.any { it.kind == EntitlementKind.PLAN }) {
        RestrictionReason.PLAN_REQUIRED
      } else {
        RestrictionReason.OPTION_REQUIRED
      }
    return RestrictedPermission(permission = permission, reason = reason, expiredAt = null)
  }

  private fun reasonForExpired(source: EntitlementSource): RestrictionReason =
    when (source) {
      EntitlementSource.SUBSCRIPTION -> RestrictionReason.SUBSCRIPTION_EXPIRED
      EntitlementSource.TRIAL -> RestrictionReason.TRIAL_EXPIRED
      EntitlementSource.OPTION -> RestrictionReason.OPTION_EXPIRED
    }
}
