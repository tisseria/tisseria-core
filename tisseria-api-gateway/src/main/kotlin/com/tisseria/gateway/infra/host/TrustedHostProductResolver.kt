package com.tisseria.gateway.infra.host

import com.tisseria.gateway.config.GatewayProperties
import org.springframework.stereotype.Component

@Component
class TrustedHostProductResolver(
  private val properties: GatewayProperties,
) {

  fun resolve(hostHeader: String?): String? {
    val host = normalizeHost(hostHeader) ?: return null
    val routing = properties.hostRouting
    val baseDomain = routing.baseDomain.trim().lowercase().removePrefix(".")
    val defaultProduct = routing.defaultProductId.trim().lowercase()

    val product =
      when {
        host == baseDomain -> defaultProduct
        host.endsWith(".$baseDomain") -> host.removeSuffix(".$baseDomain")
        else -> return null
      }

    return product
      .takeIf { it.matches(Regex("[a-z][a-z0-9-]{1,31}")) }
  }

  fun normalizeHost(hostHeader: String?): String? {
    if (hostHeader.isNullOrBlank()) {
      return null
    }
    return hostHeader.substringBefore(':').trim().lowercase()
  }
}