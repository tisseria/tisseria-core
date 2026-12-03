package com.tisseria.iam.infra.secondary.session

import com.tisseria.iam.domain.spi.AccountSecurityRecord
import com.tisseria.iam.domain.spi.AccountSecurityStatePort
import java.time.Instant
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

@Component
@ConditionalOnProperty(
  prefix = "tisseria.iam.authentication.session",
  name = ["backend"],
  havingValue = "memory",
  matchIfMissing = true,
)
class InMemoryAccountSecurityStateStore : AccountSecurityStatePort {
  private val records = linkedMapOf<String, AccountSecurityRecord>()
  private val loginEmailToCompromisedAt = mutableMapOf<String, Instant>()

  override fun markCompromised(userKey: String, at: Instant) {
    synchronized(records) {
      records[userKey] = AccountSecurityRecord(compromisedAt = at, passwordChangedAt = null)
    }
  }

  override fun linkCompromiseLoginEmail(normalizedEmail: String, compromisedAt: Instant) {
    val email = normalizedEmail.trim().lowercase()
    if (email.isEmpty()) {
      return
    }
    synchronized(records) {
      loginEmailToCompromisedAt[email] = compromisedAt
    }
  }

  override fun markPasswordChanged(userKey: String, at: Instant) {
    synchronized(records) {
      val existing = records[userKey] ?: return
      records[userKey] = existing.copy(passwordChangedAt = at)
    }
  }

  override fun alignPasswordChangedAfterCompromise(userKey: String, at: Instant) {
    synchronized(records) {
      val anchor = records[userKey] ?: return
      records.keys.toList().forEach { key ->
        val record = records[key] ?: return@forEach
        if (record.compromisedAt == anchor.compromisedAt) {
          records[key] = record.copy(passwordChangedAt = at)
        }
      }
    }
  }

  override fun find(userKey: String): AccountSecurityRecord? =
    synchronized(records) {
      records[userKey]
    }

  override fun hasPendingCompromise(loginIdentifier: String): Boolean {
    val id = loginIdentifier.trim()
    if (id.isEmpty()) {
      return false
    }
    synchronized(records) {
      records[id]?.let { return !rotated(it) }
      records.entries.forEach { (storedKey, record) ->
        if (!rotated(record) && storedKey.equals(id, ignoreCase = true)) {
          return true
        }
      }
      loginEmailToCompromisedAt[id.lowercase()]?.let { compromisedAt ->
        val pending =
          records.values.any { record ->
            record.compromisedAt == compromisedAt && !rotated(record)
          }
        if (!pending) {
          loginEmailToCompromisedAt.remove(id.lowercase())
        }
        return pending
      }
    }
    return false
  }

  private fun rotated(record: AccountSecurityRecord): Boolean {
    val rotated = record.passwordChangedAt ?: return false
    return rotated.isAfter(record.compromisedAt)
  }

  fun clear() {
    synchronized(records) {
      records.clear()
      loginEmailToCompromisedAt.clear()
    }
  }
}
