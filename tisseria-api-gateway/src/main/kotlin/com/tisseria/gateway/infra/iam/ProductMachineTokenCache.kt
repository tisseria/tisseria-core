package com.tisseria.gateway.infra.iam

import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

@Component
class ProductMachineTokenCache(
  private val iam: IamPublicClient,
  private val clock: Clock = Clock.systemUTC(),
) {
  private val lock = Any()
  private val cached = ConcurrentHashMap<String, CachedToken>()

  fun token(productId: String): String {
    val product = productId.trim().lowercase()
    synchronized(lock) {
      val now = clock.instant()
      cached[product]?.let { current ->
        if (now.isBefore(current.expiresAt)) {
          return current.value
        }
      }
      val issued = iam.machineToken(product)
      val lifetime = (issued.expiresIn - EXPIRY_SKEW_SECONDS).coerceAtLeast(1).toLong()
      val stored = CachedToken(issued.accessToken, now.plusSeconds(lifetime))
      cached[product] = stored
      return stored.value
    }
  }

  private data class CachedToken(
    val value: String,
    val expiresAt: Instant,
  )

  private companion object {
    const val EXPIRY_SKEW_SECONDS = 30
  }
}
