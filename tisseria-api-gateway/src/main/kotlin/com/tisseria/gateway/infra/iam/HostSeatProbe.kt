package com.tisseria.gateway.infra.iam

import org.springframework.stereotype.Component

fun interface HostSeatProbe {
  fun hasActiveSeat(bearer: String, productId: String, tenantId: String): Boolean
}

@Component
class IamHostSeatProbe(
  private val iam: IamPublicClient,
) : HostSeatProbe {
  override fun hasActiveSeat(bearer: String, productId: String, tenantId: String): Boolean {
    val tenant = tenantId.trim()
    if (tenant.isEmpty() || tenant.contains('/')) return false
    val response =
      try {
        iam.get("/api/v1/access/context/me/$tenant", bearer, productId)
      } catch (_: Exception) {
        return false
      }
    return response.status in 200..299 && response.body.isNotBlank()
  }
}
