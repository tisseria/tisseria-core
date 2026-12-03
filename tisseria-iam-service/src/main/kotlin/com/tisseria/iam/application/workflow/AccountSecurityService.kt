package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.AccountSecurityApi
import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.spi.AccountSecurityStatePort
import com.tisseria.iam.domain.spi.IdentityProviderPort
import java.time.Clock
import java.time.Instant
import org.slf4j.LoggerFactory

class AccountSecurityService(
  private val state: AccountSecurityStatePort,
  private val identities: IdentityProviderPort,
  private val accessGuard: AccountAccessGuard,
  private val userPoolId: String,
  private val clock: Clock,
) : AccountSecurityApi {
  override fun markCompromised(userKeys: Set<String>) {
    val keys = userKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (keys.isEmpty() || userPoolId.isBlank()) {
      throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    }
    val at = clock.instant()
    keys.forEach { state.markCompromised(it, at) }
    keys
      .filter { it.contains('@') }
      .map { it.lowercase() }
      .distinct()
      .forEach { state.linkCompromiseLoginEmail(it, at) }
    log.warn("auth.account.compromised keys={}", keys)
    val loginName = keys.firstOrNull { it.contains('@') } ?: keys.first()
    identities.revokeSessions(userPoolId, loginName)
    log.info("auth.account.sessions_revoked username={}", loginName)
  }

  override fun assertTokenAllowed(username: String?, subject: String, issuedAt: Instant?) {
    accessGuard.assertTokenAllowed(username, subject, issuedAt)
  }

  companion object {
    private val log = LoggerFactory.getLogger(AccountSecurityService::class.java)
  }
}
