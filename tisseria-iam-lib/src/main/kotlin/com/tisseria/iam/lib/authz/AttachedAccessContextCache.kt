package com.tisseria.iam.lib.authz

import java.time.Clock
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

class AttachedAccessContextCache(
  private val clock: Clock = Clock.systemUTC(),
) {
  private val bySubject = ConcurrentHashMap<String, AttachedAccessContext>()

  fun find(productId: String, tenantId: String, subject: String): AttachedAccessContext? {
    val key = key(productId, tenantId, subject)
    val entry = bySubject[key] ?: return null
    if (!clock.instant().isBefore(entry.validUntil)) {
      bySubject.remove(key, entry)
      return null
    }
    return entry
  }

  fun put(productId: String, subject: String, incoming: AttachedAccessContext) {
    if (!clock.instant().isBefore(incoming.validUntil)) return
    val product = productId.trim().lowercase()
    val tenant = incoming.tenantId.trim()
    val sub = subject.trim()
    if (product.isEmpty() || tenant.isEmpty() || sub.isEmpty() || incoming.membershipId.isBlank()) return
    if (incoming.productId != product) return
    val key = key(product, tenant, sub)
    bySubject.compute(key) { _, existing ->
      if (existing != null && incoming.validUntil.isBefore(existing.validUntil)) existing else incoming
    }
  }

  private fun key(productId: String, tenantId: String, subject: String): String =
    "${productId.trim().lowercase()}|${tenantId.trim()}|${subject.trim()}"
}

data class AttachedAccessContext(
  val productId: String,
  val tenantId: String,
  val membershipId: String,
  val effectivePermissions: Set<String>,
  val validUntil: Instant,
)
