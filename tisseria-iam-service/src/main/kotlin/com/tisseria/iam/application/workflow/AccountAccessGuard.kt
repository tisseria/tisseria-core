package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.spi.AccountSecurityRecord
import com.tisseria.iam.domain.spi.AccountSecurityStatePort
import java.time.Instant
import java.time.temporal.ChronoUnit
import org.slf4j.LoggerFactory

class AccountAccessGuard(
  private val state: AccountSecurityStatePort,
) {
  fun assertTokenAllowed(username: String?, subject: String, issuedAt: Instant?) {
    val keys =
      listOfNotNull(
        username?.trim()?.takeIf { it.isNotEmpty() },
        subject.trim().takeIf { it.isNotEmpty() },
      )
    if (keys.any { isRevoked(state.find(it), issuedAt) }) {
      log.warn("auth.access.revoked username={} subject={}", username, subject)
      throw AuthenticationFailures.exception(IamErrorCode.ACCESS_REVOKED)
    }
  }

  fun requiresPasswordChange(username: String): Boolean = state.hasPendingCompromise(username.trim())

  fun linkCompromiseAlias(aliasKey: String, existingKey: String) {
    val alias = aliasKey.trim()
    val existing = existingKey.trim()
    if (alias.isEmpty() || existing.isEmpty() || alias.equals(existing, ignoreCase = true)) {
      return
    }
    val record = state.find(existing) ?: return
    if (state.find(alias) == null) {
      state.markCompromised(alias, record.compromisedAt)
    }
  }

  fun markPasswordChanged(username: String, at: Instant) {
    val key = username.trim()
    state.markPasswordChanged(key, at)
    state.alignPasswordChangedAfterCompromise(key, at)
  }

  private fun isRevoked(record: AccountSecurityRecord?, issuedAt: Instant?): Boolean {
    if (record == null) {
      return false
    }
    val rotated = record.passwordChangedAt
    if (issuedAt == null || rotated == null || !rotated.isAfter(record.compromisedAt)) {
      return true
    }
    return issuedAt.isBefore(rotated.truncatedTo(ChronoUnit.SECONDS))
  }

  private fun passwordRotatedAfterCompromise(record: AccountSecurityRecord): Boolean {
    val rotated = record.passwordChangedAt ?: return false
    return rotated.isAfter(record.compromisedAt)
  }

  companion object {
    private val log = LoggerFactory.getLogger(AccountAccessGuard::class.java)
  }
}
