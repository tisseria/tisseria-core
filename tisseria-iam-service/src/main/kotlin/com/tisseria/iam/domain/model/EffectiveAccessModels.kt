package com.tisseria.iam.domain.model

import java.time.Instant

data class ActiveMembership(
  val productId: String,
  val tenantId: String,
  val userId: String,
  val membershipId: String,
  val roles: Set<String>,
  val userActive: Boolean = true,
  val tenantActive: Boolean = true,
  val membershipActive: Boolean = true,
  val securityIdentifiers: Set<String> = emptySet(),
) {
  fun isFullyActive(): Boolean = userActive && tenantActive && membershipActive
}

enum class EntitlementKind {
  PLAN,
  OPTION,
}

enum class EntitlementSource {
  SUBSCRIPTION,
  TRIAL,
  OPTION,
}

data class EntitlementRequirement(
  val code: String,
  val kind: EntitlementKind,
)

data class PermissionCommercialRule(
  val permission: String,
  val requiredEntitlements: Set<EntitlementRequirement>,
) {
  val isCommercial: Boolean get() = requiredEntitlements.isNotEmpty()
}

data class ProductPermissionCatalog(
  val productId: String,
  val rulesByPermission: Map<String, PermissionCommercialRule>,
)

data class TenantEntitlement(
  val code: String,
  val source: EntitlementSource,
  val startsAt: Instant,
  val endsAt: Instant? = null,
) {
  fun isActiveAt(now: Instant): Boolean =
    !now.isBefore(startsAt) && (endsAt == null || now.isBefore(endsAt))

  fun isExpiredAt(now: Instant): Boolean =
    endsAt != null && !now.isBefore(endsAt)

  fun isFutureAt(now: Instant): Boolean =
    now.isBefore(startsAt)
}

enum class RestrictionReason {
  SUBSCRIPTION_EXPIRED,
  TRIAL_EXPIRED,
  OPTION_EXPIRED,
  PLAN_REQUIRED,
  OPTION_REQUIRED,
}

data class RestrictedPermission(
  val permission: String,
  val reason: RestrictionReason,
  val expiredAt: Instant? = null,
)

data class AccessContext(
  val productId: String,
  val tenantId: String,
  val userId: String,
  val membershipId: String,
  val roles: List<String>,
  val effectivePermissions: List<String>,
  val restrictedPermissions: List<RestrictedPermission>,
  val validUntil: Instant,
)
