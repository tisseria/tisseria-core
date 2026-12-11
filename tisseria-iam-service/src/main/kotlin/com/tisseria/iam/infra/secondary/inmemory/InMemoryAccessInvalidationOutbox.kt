package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.model.AccessContextInvalidated
import com.tisseria.iam.domain.spi.AccessInvalidationOutboxSpi
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class InMemoryAccessInvalidationOutbox : AccessInvalidationOutboxSpi {
  private val rows = ConcurrentHashMap<String, AccessContextInvalidated>()
  private val order = CopyOnWriteArrayList<String>()

  override fun append(event: AccessContextInvalidated) {
    val normalized = event.normalized()
    rows[normalized.invalidationId] = normalized
    order.add(normalized.invalidationId)
  }

  fun recorded(productId: String, tenantId: String, membershipId: String): List<AccessContextInvalidated> {
    val product = productId.trim().lowercase()
    val tenant = tenantId.trim()
    val membership = membershipId.trim()
    return order.mapNotNull { rows[it] }
      .filter { it.productId == product && it.tenantId == tenant && it.membershipId == membership }
  }

  fun clear() {
    rows.clear()
    order.clear()
  }
}
