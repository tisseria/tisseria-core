package com.tisseria.iam.infra.secondary.session

import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.ChallengeParameters
import com.tisseria.iam.domain.model.ChallengePhase
import com.tisseria.iam.domain.model.ChallengeSession
import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.domain.spi.ChallengeSessionPort
import com.tisseria.iam.infra.config.AuthenticationProperties
import io.lettuce.core.RedisClient
import io.lettuce.core.ScriptOutputType
import io.lettuce.core.api.sync.RedisCommands
import java.time.Instant
import java.util.UUID
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.DisposableBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
@ConditionalOnProperty(
  prefix = "tisseria.iam.authentication.session",
  name = ["backend"],
  havingValue = "redis",
)
class RedisChallengeSessionStore(
  properties: AuthenticationProperties,
  private val objectMapper: ObjectMapper,
) : ChallengeSessionPort, DisposableBean {
  private val client = RedisClient.create(properties.session.redisUri)
  private val connection = client.connect()
  private val commands: RedisCommands<String, String> = connection.sync()

  init {
    try {
      commands.ping()
      log.info("auth.session.redis.ready")
    } catch (ex: RuntimeException) {
      log.error("auth.session.redis.unavailable", ex)
      throw IllegalStateException("Redis challenge store unavailable", ex)
    }
  }

  override fun save(session: ChallengeSession, now: Instant): ChallengeSession {
    val stored = assignId(session, now)
    write(stored, claimed = false, now = now)
    return stored
  }

  override fun claim(id: String, binding: String, now: Instant): ChallengeSession? =
    redis {
      val payload =
        commands.eval<String>(
          CLAIM,
          ScriptOutputType.VALUE,
          arrayOf(key(id)),
          now.epochSecond.toString(),
          binding,
        )
      payload?.let { read(it) }
    }

  override fun release(session: ChallengeSession) {
    redis {
      commands.eval<Long>(
        RELEASE,
        ScriptOutputType.INTEGER,
        arrayOf(key(session.id)),
        objectMapper.writeValueAsString(SessionPayload.from(session)),
        session.attempts.toString(),
      )
    }
  }

  override fun replace(previousId: String, session: ChallengeSession, now: Instant): ChallengeSession {
    val stored = assignId(session, now)
    val ttlMillis = ttlMillis(stored, now)
    redis {
      commands.eval<Long>(
        REPLACE,
        ScriptOutputType.INTEGER,
        arrayOf(key(previousId), key(stored.id)),
        objectMapper.writeValueAsString(SessionPayload.from(stored)),
        stored.binding,
        stored.expiresAt.epochSecond.toString(),
        ttlMillis.toString(),
      )
    }
    return stored
  }

  override fun complete(id: String) {
    redis { commands.del(key(id)) }
  }

  override fun destroy() {
    connection.close()
    client.shutdown()
  }

  private fun write(session: ChallengeSession, claimed: Boolean, now: Instant) {
    val ttlMillis = ttlMillis(session, now)
    redis {
      val key = key(session.id)
      commands.hset(
        key,
        mapOf(
          "payload" to objectMapper.writeValueAsString(SessionPayload.from(session)),
          "claimed" to if (claimed) "1" else "0",
          "binding" to session.binding,
          "expiresAt" to session.expiresAt.epochSecond.toString(),
        ),
      )
      commands.pexpire(key, ttlMillis)
    }
  }

  private fun assignId(session: ChallengeSession, now: Instant): ChallengeSession {
    if (!session.expiresAt.isAfter(now)) {
      throw AuthenticationFailures.exception(IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED)
    }
    return session.copy(id = session.id.ifBlank { "ch-${UUID.randomUUID()}" })
  }

  private fun ttlMillis(session: ChallengeSession, now: Instant): Long =
    java.time.Duration.between(now, session.expiresAt).toMillis().coerceAtLeast(1)

  private fun read(payload: String): ChallengeSession = objectMapper.readValue(payload, SessionPayload::class.java).toSession()

  private fun key(id: String) = "tisseria:iam:auth:challenge:$id"

  private fun <T> redis(block: () -> T): T =
    try {
      block()
    } catch (ex: IamException) {
      throw ex
    } catch (ex: RuntimeException) {
      log.error("auth.session.redis.failed", ex)
      throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    }

  data class SessionPayload(
    val id: String,
    val type: String,
    val providerSession: String,
    val providerChallengeName: String,
    val productCode: String,
    val username: String,
    val binding: String,
    val expiresAtEpoch: Long,
    val attempts: Int,
    val phase: String,
    val reason: String?,
    val destination: String?,
    val secretCode: String?,
    val pendingAccessToken: String? = null,
    val pendingRefreshToken: String? = null,
    val pendingExpiresInSeconds: Int? = null,
  ) {
    fun toSession(): ChallengeSession =
      ChallengeSession(
        id = id,
        type = ChallengeType.valueOf(type),
        providerSession = providerSession,
        providerChallengeName = providerChallengeName,
        productCode = productCode,
        username = username,
        binding = binding,
        expiresAt = Instant.ofEpochSecond(expiresAtEpoch),
        attempts = attempts,
        phase = ChallengePhase.valueOf(phase),
        reason = reason,
        parameters = ChallengeParameters(destination = destination, secretCode = secretCode),
        pendingAccessToken = pendingAccessToken,
        pendingRefreshToken = pendingRefreshToken,
        pendingExpiresInSeconds = pendingExpiresInSeconds,
      )

    companion object {
      fun from(session: ChallengeSession) =
        SessionPayload(
          id = session.id,
          type = session.type.name,
          providerSession = session.providerSession,
          providerChallengeName = session.providerChallengeName,
          productCode = session.productCode,
          username = session.username,
          binding = session.binding,
          expiresAtEpoch = session.expiresAt.epochSecond,
          attempts = session.attempts,
          phase = session.phase.name,
          reason = session.reason,
          destination = session.parameters.destination,
          secretCode = session.parameters.secretCode,
          pendingAccessToken = session.pendingAccessToken,
          pendingRefreshToken = session.pendingRefreshToken,
          pendingExpiresInSeconds = session.pendingExpiresInSeconds,
        )
    }
  }

  companion object {
    private val log = LoggerFactory.getLogger(RedisChallengeSessionStore::class.java)

    private val CLAIM =
      """
      if redis.call('EXISTS', KEYS[1]) == 0 then return nil end
      local exp = tonumber(redis.call('HGET', KEYS[1], 'expiresAt'))
      local now = tonumber(ARGV[1])
      if exp == nil or exp <= now then redis.call('DEL', KEYS[1]) return nil end
      if redis.call('HGET', KEYS[1], 'binding') ~= ARGV[2] then return nil end
      if redis.call('HGET', KEYS[1], 'claimed') == '1' then return nil end
      redis.call('HSET', KEYS[1], 'claimed', '1')
      return redis.call('HGET', KEYS[1], 'payload')
      """.trimIndent()

    private val RELEASE =
      """
      if redis.call('EXISTS', KEYS[1]) == 0 then return 0 end
      redis.call('HSET', KEYS[1], 'payload', ARGV[1], 'claimed', '0')
      return 1
      """.trimIndent()

    private val REPLACE =
      """
      redis.call('DEL', KEYS[1])
      redis.call('HSET', KEYS[2], 'payload', ARGV[1], 'claimed', '0', 'binding', ARGV[2], 'expiresAt', ARGV[3])
      redis.call('PEXPIRE', KEYS[2], ARGV[4])
      return 1
      """.trimIndent()
  }
}
