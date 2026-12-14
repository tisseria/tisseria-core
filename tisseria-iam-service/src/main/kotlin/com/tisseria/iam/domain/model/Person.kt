package com.tisseria.iam.domain.model

/**
 * Profile shared by every seat of one Cognito subject.
 * A seat stays a [Membership]: product, tenant, roles, state and origin.
 */
data class Person(
  val externalId: String,
  val username: String? = null,
  val firstName: String? = null,
  val lastName: String? = null,
  val email: String? = null,
  val phoneNumber: String? = null,
  /**
   * `true` when the number was confirmed, `false` when it is known and unverified,
   * `null` on a profile that already existed before the number was checked.
   */
  val phoneVerified: Boolean? = null,
) {
  fun normalized(): Person =
    copy(
      externalId = externalId.trim(),
      username = username?.trim()?.takeIf(String::isNotEmpty),
      firstName = firstName?.trim()?.takeIf(String::isNotEmpty),
      lastName = lastName?.trim()?.takeIf(String::isNotEmpty),
      email = email?.trim()?.takeIf(String::isNotEmpty)?.lowercase(),
      phoneNumber = phoneNumber?.trim()?.takeIf(String::isNotEmpty),
    )

  fun applyTo(membership: Membership): Membership =
    membership.copy(
      username = username ?: membership.username,
      firstName = firstName ?: membership.firstName,
      lastName = lastName ?: membership.lastName,
      email = email ?: membership.email,
      phoneNumber = phoneNumber,
      phoneVerified = phoneVerified,
    )

  companion object {
    /** A seat created with a phone is unverified. A seat without a phone leaves the flag unset. */
    fun fromNewSeat(membership: Membership): Person =
      Person(
        externalId = membership.externalId,
        username = membership.username,
        firstName = membership.firstName,
        lastName = membership.lastName,
        email = membership.email,
        phoneNumber = membership.phoneNumber,
        phoneVerified = if (membership.phoneNumber != null) false else null,
      ).normalized()
  }
}
