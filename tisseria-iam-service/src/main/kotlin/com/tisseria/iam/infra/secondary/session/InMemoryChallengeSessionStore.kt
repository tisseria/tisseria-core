package com.tisseria.iam.infra.secondary.session

import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.ChallengeSession
import com.tisseria.iam.domain.spi.ChallengeSessionPort
import java.time.Instant
import java.util.UUID
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

@Component
@ConditionalOnProperty(
  prefix = "tisseria.iam.authentication.session",
  name = ["backend"],
  havingValue = "memory",
  matchIfMissing = true,
)
class InMemoryChallengeSessionStore : ChallengeSessionPort {
  private val lock = Any()
  private val sessions = linkedMapOf<String, Stored>()

  override fun save(session: ChallengeSession, now: Instant): ChallengeSession =
    synchronized(lock) {
      val stored = assignId(session, now)
      sessions[stored.id] = Stored(session = stored, claimed = false)
      stored
    }

  override fun claim(id: String, binding: String, now: Instant): ChallengeSession? =
    synchronized(lock) {
      val current = sessions[id] ?: return null
      if (current.claimed || current.session.binding != binding) {
        return null
      }
      if (!current.session.expiresAt.isAfter(now)) {
        sessions.remove(id)
        return null
      }
      sessions[id] = current.copy(claimed = true)
      current.session
    }

  override fun release(session: ChallengeSession) {
    synchronized(lock) {
      val current = sessions[session.id] ?: return
      sessions[session.id] = Stored(session = session.copy(id = current.session.id), claimed = false)
    }
  }

  override fun replace(previousId: String, session: ChallengeSession, now: Instant): ChallengeSession =
    synchronized(lock) {
      sessions.remove(previousId)
      val stored = assignId(session, now)
      sessions[stored.id] = Stored(session = stored, claimed = false)
      stored
    }

  override fun complete(id: String) {
    synchronized(lock) {
      sessions.remove(id)
    }
  }

  fun clear() {
    synchronized(lock) {
      sessions.clear()
    }
  }

  private fun assignId(session: ChallengeSession, now: Instant): ChallengeSession {
    if (!session.expiresAt.isAfter(now)) {
      throw AuthenticationFailures.exception(IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED)
    }
    val id = session.id.ifBlank { "ch-${UUID.randomUUID()}" }
    return session.copy(id = id)
  }

  private data class Stored(
    val session: ChallengeSession,
    val claimed: Boolean,
  )
}
