package com.tisseria.iam.domain.model

enum class MembershipState {
  PENDING,
  ACTIVE,
  SUSPENDED,
  REMOVED,
}

enum class MembershipOrigin {
  ACCOUNT_OPENING,
  GRANTED,
}

data class Membership(
  val membershipId: String,
  val productId: String,
  val tenantId: String,
  val userId: String,
  val roles: Set<String>,
  val state: MembershipState,
  val origin: MembershipOrigin = MembershipOrigin.GRANTED,
  val securityIdentifiers: Set<String> = emptySet(),
) {
  fun normalized(): Membership =
    copy(
      membershipId = membershipId.trim(),
      productId = productId.trim().lowercase(),
      tenantId = tenantId.trim(),
      userId = userId.trim(),
      roles = roles.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
      securityIdentifiers = securityIdentifiers.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
    )
}
