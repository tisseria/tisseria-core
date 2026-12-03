package com.tisseria.iam.domain.spi

import java.time.Instant

data class AccountSecurityRecord(
  val compromisedAt: Instant,
  val passwordChangedAt: Instant?,
)

interface AccountSecurityStatePort {
  fun markCompromised(userKey: String, at: Instant)

  fun linkCompromiseLoginEmail(normalizedEmail: String, compromisedAt: Instant)

  fun markPasswordChanged(userKey: String, at: Instant)

  fun alignPasswordChangedAfterCompromise(userKey: String, at: Instant)

  fun find(userKey: String): AccountSecurityRecord?

  fun hasPendingCompromise(loginIdentifier: String): Boolean
}
