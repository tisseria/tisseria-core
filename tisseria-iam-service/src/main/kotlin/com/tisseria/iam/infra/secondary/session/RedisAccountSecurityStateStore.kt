package com.tisseria.iam.infra.secondary.session

import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.spi.AccountSecurityRecord
import com.tisseria.iam.domain.spi.AccountSecurityStatePort
import com.tisseria.iam.infra.config.AuthenticationProperties
import io.lettuce.core.RedisClient
import java.time.Instant
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.DisposableBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

@Component
@ConditionalOnProperty(
  prefix = "tisseria.iam.authentication.session",
  name = ["backend"],
  havingValue = "redis",
)
class RedisAccountSecurityStateStore(
  properties: AuthenticationProperties,
) : AccountSecurityStatePort, DisposableBean {
  private val client = RedisClient.create(properties.session.redisUri)
  private val connection = client.connect()
  private val commands = connection.sync()

  init {
    try {
      commands.ping()
      log.info("auth.account.redis.ready")
    } catch (ex: RuntimeException) {
      log.error("auth.account.redis.unavailable", ex)
      throw IllegalStateException("Redis account security store unavailable", ex)
    }
  }

  override fun markCompromised(userKey: String, at: Instant) {
    redis {
      commands.hset(
        key(userKey),
        mapOf(
          "compromisedAt" to at.epochSecond.toString(),
          "passwordChangedAt" to "",
        ),
      )
    }
  }

  override fun linkCompromiseLoginEmail(normalizedEmail: String, compromisedAt: Instant) {
    val email = normalizedEmail.trim().lowercase()
    if (email.isEmpty()) {
      return
    }
    redis {
      commands.set(loginEmailKey(email), compromisedAt.epochSecond.toString())
    }
  }

  override fun markPasswordChanged(userKey: String, at: Instant) {
    redis {
      if (commands.exists(key(userKey)) != 0L) {
        commands.hset(key(userKey), "passwordChangedAt", at.epochSecond.toString())
      }
    }
  }

  override fun alignPasswordChangedAfterCompromise(userKey: String, at: Instant) {
    redis {
      val compromisedAt = commands.hget(key(userKey), "compromisedAt") ?: return@redis
      val epoch = at.epochSecond.toString()
      commands.keys("tisseria:iam:auth:security:*").forEach { redisKey ->
        if (commands.hget(redisKey, "compromisedAt") == compromisedAt) {
          commands.hset(redisKey, "passwordChangedAt", epoch)
        }
      }
    }
  }

  override fun find(userKey: String): AccountSecurityRecord? =
    redis {
      val values = commands.hgetall(key(userKey))
      val compromised = values["compromisedAt"]?.toLongOrNull() ?: return@redis null
      val changed = values["passwordChangedAt"]?.toLongOrNull()
      AccountSecurityRecord(
        compromisedAt = Instant.ofEpochSecond(compromised),
        passwordChangedAt = changed?.let(Instant::ofEpochSecond),
      )
    }

  override fun hasPendingCompromise(loginIdentifier: String): Boolean {
    val id = loginIdentifier.trim()
    if (id.isEmpty()) {
      return false
    }
    return redis {
      find(id)?.let { return@redis pending(record = it) }
      commands.keys("tisseria:iam:auth:security:*").any { redisKey ->
        val suffix = redisKey.removePrefix("tisseria:iam:auth:security:")
        if (!suffix.equals(id, ignoreCase = true)) {
          return@any false
        }
        val values = commands.hgetall(redisKey)
        val compromised = values["compromisedAt"]?.toLongOrNull() ?: return@any false
        val changed = values["passwordChangedAt"]?.toLongOrNull()
        pending(
          AccountSecurityRecord(
            compromisedAt = Instant.ofEpochSecond(compromised),
            passwordChangedAt = changed?.let(Instant::ofEpochSecond),
          ),
        )
      }
      commands.get(loginEmailKey(id.lowercase()))?.toLongOrNull()?.let { compromisedEpoch ->
        val compromisedAt = Instant.ofEpochSecond(compromisedEpoch)
        val anyPending =
          commands.keys("tisseria:iam:auth:security:*").any { redisKey ->
            val values = commands.hgetall(redisKey)
            val compromised = values["compromisedAt"]?.toLongOrNull() ?: return@any false
            if (Instant.ofEpochSecond(compromised) != compromisedAt) {
              return@any false
            }
            val changed = values["passwordChangedAt"]?.toLongOrNull()
            pending(
              AccountSecurityRecord(
                compromisedAt = compromisedAt,
                passwordChangedAt = changed?.let(Instant::ofEpochSecond),
              ),
            )
          }
        if (!anyPending) {
          commands.del(loginEmailKey(id.lowercase()))
        }
        return@redis anyPending
      }
      false
    }
  }

  private fun pending(record: AccountSecurityRecord): Boolean {
    val rotated = record.passwordChangedAt ?: return true
    return !rotated.isAfter(record.compromisedAt)
  }

  override fun destroy() {
    connection.close()
    client.shutdown()
  }

  private fun key(userKey: String) = "tisseria:iam:auth:security:$userKey"

  private fun loginEmailKey(normalizedEmail: String) = "tisseria:iam:auth:security-login-email:$normalizedEmail"

  private fun <T> redis(block: () -> T): T =
    try {
      block()
    } catch (ex: RuntimeException) {
      log.error("auth.account.redis.failed", ex)
      throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    }

  companion object {
    private val log = LoggerFactory.getLogger(RedisAccountSecurityStateStore::class.java)
  }
}
