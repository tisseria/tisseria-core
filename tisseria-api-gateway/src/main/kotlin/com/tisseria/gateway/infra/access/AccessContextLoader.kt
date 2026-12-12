package com.tisseria.gateway.infra.access

import com.tisseria.gateway.infra.iam.IamPublicClient
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.time.Instant

@Component
class AccessContextLoader(
  private val iam: IamPublicClient,
  private val cache: AccessContextCache,
  private val objectMapper: ObjectMapper,
) {
  fun load(humanBearer: String, productId: String, subject: String, tenantId: String): String? {
    val tenant = tenantId.trim()
    if (tenant.isEmpty() || subject.isBlank()) {
      return null
    }
    cache.find(productId, tenant, subject)?.let { return it }
    val response =
      try {
        iam.get("/api/v1/access/context/me/$tenant", humanBearer)
      } catch (ex: Exception) {
        log.warn("gateway.access_context.load_failed product={} tenant={}", productId, tenant)
        return null
      }
    if (response.status !in 200..299 || response.body.isBlank()) {
      log.warn(
        "gateway.access_context.load_rejected product={} tenant={} status={}",
        productId,
        tenant,
        response.status,
      )
      return null
    }
    remember(productId, subject, response.body)
    return response.body
  }

  fun remember(productId: String, subject: String, json: String) {
    val node = runCatching { objectMapper.readTree(json) }.getOrNull() ?: return
    val tenantId = node.path("tenantId").asString("").trim()
    val membershipId = node.path("membershipId").asString("").trim()
    val validUntil = runCatching { Instant.parse(node.path("validUntil").asString("")) }.getOrNull() ?: return
    cache.put(
      productId = productId,
      tenantId = tenantId,
      subject = subject,
      membershipId = membershipId,
      validUntil = validUntil,
      json = json,
    )
  }

  companion object {
    const val HEADER: String = "X-Tisseria-Access-Context"
    private val log = LoggerFactory.getLogger(AccessContextLoader::class.java)
  }
}
