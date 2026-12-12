package com.tisseria.gateway.infra.access

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
class AccessContextInvalidationHandler(
  private val cache: AccessContextCache,
  private val objectMapper: ObjectMapper,
) {
  fun onMessage(payload: String) {
    val node = runCatching { objectMapper.readTree(payload) }.getOrNull() ?: return
    if (node.path("eventType").asString("") != EVENT_TYPE) {
      return
    }
    val productId = node.path("productId").asString("").trim().lowercase()
    val tenantId = node.path("tenantId").asString("").trim()
    val membershipId = node.path("membershipId").asString("").trim()
    if (productId.isEmpty() || tenantId.isEmpty() || membershipId.isEmpty()) {
      return
    }
    cache.invalidate(productId, tenantId, membershipId)
    log.info(
      "gateway.access_context.invalidated product={} tenant={} reason={}",
      productId,
      tenantId,
      node.path("reason").asString(""),
    )
  }

  companion object {
    const val EVENT_TYPE: String = "AccessContextInvalidated"
    private val log = LoggerFactory.getLogger(AccessContextInvalidationHandler::class.java)
  }
}
