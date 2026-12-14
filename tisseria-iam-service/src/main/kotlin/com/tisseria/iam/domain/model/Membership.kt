package com.tisseria.iam.domain.model

import java.time.Instant

enum class MembershipState {
  /** @deprecated Stored value for legacy rows; treated as [INVITED] in the API. */
  PENDING,
  /** Administratively created; first sign-in not completed. */
  INVITED,
  /** Sign-in started; mandatory challenges (password, email, MFA) still open. */
  ACTIVATION_PENDING,
  ACTIVE,
  SUSPENDED,
  REMOVED,
}

enum class MembershipOrigin {
  ACCOUNT_OPENING,
  GRANTED,
  /** Siège posé par la console Tisseria. Absent de l’annuaire du produit. */
  PLATFORM_GRANT,
}

data class Membership(
  val membershipId: String,
  val productId: String,
  val tenantId: String,
  val roles: Set<String>,
  val state: MembershipState,
  val origin: MembershipOrigin = MembershipOrigin.GRANTED,
  val securityIdentifiers: Set<String> = emptySet(),
  val externalId: String,
  val username: String? = null,
  val firstName: String? = null,
  val lastName: String? = null,
  val phoneNumber: String? = null,
  /** Login email (Cognito); set on administrative creation, not used as the business username. */
  val email: String? = null,
  /** Copied from the person. Null on seats that predate phone verification. */
  val phoneVerified: Boolean? = null,
  val createdAt: Instant? = null,
  val lastLoginAt: Instant? = null,
) {
  fun normalized(): Membership =
    copy(
      membershipId = membershipId.trim(),
      productId = productId.trim().lowercase(),
      tenantId = tenantId.trim(),
      roles = roles.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
      securityIdentifiers = securityIdentifiers.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
      externalId = externalId.trim(),
      username = username?.trim()?.takeIf(String::isNotEmpty),
      firstName = firstName?.trim()?.takeIf(String::isNotEmpty),
      lastName = lastName?.trim()?.takeIf(String::isNotEmpty),
      phoneNumber = phoneNumber?.trim()?.takeIf(String::isNotEmpty),
      email = email?.trim()?.takeIf(String::isNotEmpty)?.lowercase(),
    )
}