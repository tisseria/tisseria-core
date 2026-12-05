package com.tisseria.iam.domain.model

import java.time.Instant

data class AccessContextInvalidated(
  val invalidationId: String,
  val productId: String,
  val tenantId: String,
  val userId: String,
  val occurredAt: Instant,
  val reason: String,
  val contractVersion: Int = CONTRACT_VERSION,
) {
  fun normalized(): AccessContextInvalidated =
    copy(
      invalidationId = invalidationId.trim(),
      productId = productId.trim().lowercase(),
      tenantId = tenantId.trim(),
      userId = userId.trim(),
      reason = reason.trim(),
    )

  companion object {
    const val EVENT_TYPE: String = "AccessContextInvalidated"
    const val CONTRACT_VERSION: Int = 1
    const val MEMBERSHIP_SUSPENDED: String = "MEMBERSHIP_SUSPENDED"
    const val MEMBERSHIP_ACTIVATED: String = "MEMBERSHIP_ACTIVATED"
    const val MEMBERSHIP_REMOVED: String = "MEMBERSHIP_REMOVED"
    const val MEMBERSHIP_ROLES_CHANGED: String = "MEMBERSHIP_ROLES_CHANGED"
    const val ROLE_DEFINITION_CHANGED: String = "ROLE_DEFINITION_CHANGED"
  }
}
